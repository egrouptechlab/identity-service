package com.stride.identity.merchant.service;

import java.util.Optional;
import com.stride.identity.platform.reference.DocumentStatus;
import com.stride.identity.platform.reference.OrganisationProductStatus;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.merchant.model.KybDecision;

import com.stride.identity.merchant.dto.KybDecisionRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.model.KybCheckCodes;
import com.stride.identity.merchant.model.KycCheck;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditFields;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.shared.dto.FieldErrorDto;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.validation.ReasonValidator;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code POST /merchants/{id}/kyb} (ONB-05): a back-office user approves or rejects a merchant's KYB.
 *
 * <ol>
 *     <li><b>Maker ≠ checker:</b> whoever captured the merchant can never decide its KYB. Checked before
 *     anything about the KYB itself.</li>
 *     <li>KYB must still be {@code PENDING}.</li>
 *     <li>Approval needs every document reviewed and the latest check on every subject to be {@code PASS}.</li>
 *     <li>Approval makes both KYB and the merchant {@code ACTIVE}; rejection makes KYB {@code REJECTED}.</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class KybDecisionService {

    private final OrganisationRepository organisationRepository;
    private final OrganisationProductRepository organisationProductRepository;
    private final KybRecordLoader kybRecordLoader;
    private final MerchantAuditReader auditReader;
    private final MerchantProfileService profileService;
    private final AuditWriter auditWriter;
    private final MerchantSyncService merchantSyncService;
    private final Clock clock;

    @Transactional
    public MerchantProfileResponse decide(long merchantId, KybDecisionRequest request, AccessSession actor) {
        Organisation merchant = organisationRepository.findByIdAndDeletedFalse(merchantId)
                .orElseThrow(() -> new NotFoundException(MerchantLookup.MERCHANT_NOT_FOUND));
        requireCheckerIsNotMaker(merchantId, actor);

        OrganisationProduct kyb = organisationProductRepository.findByOrganisationIdAndProduct_CodeAndProductRoleAndDeletedFalse(
                merchantId, MerchantCodes.PSP_PRODUCT, MerchantCodes.MERCHANT_ROLE)
                .orElseThrow(() -> new NotFoundException("Merchant KYB record not found."));
        requirePending(kyb);

        boolean approve = request.decision() == KybDecision.APPROVE;
        String oldKybStatus = kyb.getStatus().name();
        if (approve) {
            requireNothingBlocksApproval(merchantId);
            approve(merchant, kyb);
            merchantSyncService.sendAfterCommit(merchant);
        } else {
            reject(kyb, ReasonValidator.requireReason("reason", request.reason()));
        }
        recordAudit(merchantId, approve, oldKybStatus, kyb.getStatus().name(), actor);
        return profileService.get(merchantId);
    }

    private void requireCheckerIsNotMaker(long merchantId, AccessSession actor) {
        if (!actor.isUser()) {
            throw new ForbiddenException("Only a signed-in back-office user can decide KYB.");
        }
        MerchantProfileResponse.Actor creator = Optional.ofNullable(auditReader.profileActors(merchantId).getCreatedBy())
                .orElseThrow(() -> new IllegalStateException("Merchant creation audit row is missing"));
        if (Objects.equals(creator.getId(), actor.getPrincipalId())) {
            throw ForbiddenException.makerChecker("The person who captured this merchant cannot decide its KYB.");
        }
    }

    private static void requirePending(OrganisationProduct kyb) {
        if (kyb.getStatus() != OrganisationProductStatus.PENDING) {
            throw ValidationException.field("decision", "KYB has already been decided.");
        }
    }

    private void requireNothingBlocksApproval(long merchantId) {
        KybRecords records = kybRecordLoader.load(merchantId);
        List<FieldErrorDto> blockers = new ArrayList<>();
        blockers.addAll(unreviewedDocuments(records));
        blockers.addAll(subjectsWhoseLatestCheckDidNotPass(records));
        if (!blockers.isEmpty()) {
            throw new ValidationException(ErrorCode.KYB_BLOCKED, "Resolve the outstanding KYB checks first.", blockers);
        }
    }

    private static List<FieldErrorDto> unreviewedDocuments(KybRecords records) {
        return records.documents().stream()
                .filter(document -> document.getStatus() == DocumentStatus.UPLOADED)
                .map(document -> new FieldErrorDto("documents." + document.getId(), FieldErrorDto.INVALID, "Review this document."))
                .toList();
    }

    /** Checks arrive newest first, so the first check seen for a subject is its latest. */
    private static List<FieldErrorDto> subjectsWhoseLatestCheckDidNotPass(KybRecords records) {
        Set<String> subjectsSeen = new HashSet<>();
        List<FieldErrorDto> blockers = new ArrayList<>();
        for (KycCheck check : records.checks()) {
            boolean isLatestForSubject = subjectsSeen.add(check.subjectType() + ":" + check.subjectId());
            if (isLatestForSubject && !KybCheckCodes.PASS.equals(check.getResult())) {
                blockers.add(new FieldErrorDto("checks." + check.getId(), FieldErrorDto.INVALID, "Resolve this check."));
            }
        }
        return blockers;
    }

    private void approve(Organisation merchant, OrganisationProduct kyb) {
        kyb.setStatus(OrganisationProductStatus.ACTIVE);
        kyb.setStatusDescription(null);
        kyb.setUpdatedAt(DbTime.now(clock));
        organisationProductRepository.save(kyb);

        merchant.setStatus(OrganisationStatus.ACTIVE);
        merchant.setUpdatedAt(DbTime.now(clock));
        organisationRepository.save(merchant);
    }

    private void reject(OrganisationProduct kyb, String reason) {
        kyb.setStatus(OrganisationProductStatus.REJECTED);
        kyb.setStatusDescription(reason);
        kyb.setUpdatedAt(DbTime.now(clock));
        organisationProductRepository.save(kyb);
    }

    private void recordAudit(long merchantId, boolean approved, String oldKybStatus, String newKybStatus, AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(approved ? AuditAction.KYB_APPROVED : AuditAction.KYB_REJECTED)
                .aboutMerchant(merchantId)
                .oldValues(Map.of(AuditFields.KYB_STATUS, oldKybStatus))
                .newValues(Map.of(AuditFields.KYB_STATUS, newKybStatus))
                .build());
    }
}
