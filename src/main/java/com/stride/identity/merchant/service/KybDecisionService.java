package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.merchant.model.KybDecision;

import com.stride.identity.merchant.model.AuditActor;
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
import com.stride.identity.platform.reference.StatusCodes;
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
 *     <li><b>Maker ≠ checker:</b> whoever captured the merchant can never decide its KYB. Checked first.</li>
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
    public MerchantProfileResponse decide(final long merchantId, final KybDecisionRequest request, final AccessSession actor) {
        requireCheckerIsNotMaker(merchantId, actor);

        Organisation merchant = organisationRepository.findByIdAndDeletedFalse(merchantId)
                .orElseThrow(() -> new NotFoundException(MerchantLookup.MERCHANT_NOT_FOUND));
        OrganisationProduct kyb = organisationProductRepository.findByOrganisationIdAndProduct_CodeAndProductRoleAndDeletedFalse(
                        merchantId, MerchantCodes.PSP_PRODUCT, MerchantCodes.MERCHANT_ROLE)
                .orElseThrow(() -> new NotFoundException("Merchant KYB record not found."));
        requirePending(kyb);

        boolean approve = request.decision() == KybDecision.APPROVE;
        String oldKybStatus = kyb.getStatus();
        if (approve) {
            requireNothingBlocksApproval(merchantId);
            approve(merchant, kyb);
            merchantSyncService.sendAfterCommit(merchant);
        } else {
            reject(kyb, ReasonValidator.requireReason("reason", request.reason()));
        }
        recordAudit(merchantId, approve, oldKybStatus, kyb.getStatus(), actor);
        return profileService.get(merchantId);
    }

    private void requireCheckerIsNotMaker(final long merchantId, final AccessSession actor) {
        if (!actor.isUser()) {
            throw new ForbiddenException("Only a signed-in back-office user can decide KYB.");
        }
        AuditActor creation = auditReader.profileActors(merchantId).stream()
                .filter(entry -> AuditAction.MERCHANT_CREATED.name().equals(entry.action()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Merchant creation audit row is missing"));
        if (Objects.equals(creation.actor().getId(), actor.principalId())) {
            throw ForbiddenException.makerChecker("The person who captured this merchant cannot decide its KYB.");
        }
    }

    private static void requirePending(final OrganisationProduct kyb) {
        if (!StatusCodes.PENDING.equals(kyb.getStatus())) {
            throw ValidationException.field("decision", "KYB has already been decided.");
        }
    }

    private void requireNothingBlocksApproval(final long merchantId) {
        KybRecords records = kybRecordLoader.load(merchantId);
        List<FieldErrorDto> blockers = new ArrayList<>();
        blockers.addAll(unreviewedDocuments(records));
        blockers.addAll(subjectsWhoseLatestCheckDidNotPass(records));
        if (!blockers.isEmpty()) {
            throw new ValidationException(ErrorCode.KYB_BLOCKED, "Resolve the outstanding KYB checks first.", blockers);
        }
    }

    private static List<FieldErrorDto> unreviewedDocuments(final KybRecords records) {
        return records.documents().stream()
                .filter(document -> StatusCodes.UPLOADED.equals(document.getStatus()))
                .map(document -> new FieldErrorDto("documents." + document.getId(), FieldErrorDto.INVALID, "Review this document."))
                .toList();
    }

    /** Checks arrive newest first, so the first check seen for a subject is its latest. */
    private static List<FieldErrorDto> subjectsWhoseLatestCheckDidNotPass(final KybRecords records) {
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

    private void approve(final Organisation merchant, final OrganisationProduct kyb) {
        kyb.setStatus(StatusCodes.ACTIVE);
        kyb.setStatusDescription(null);
        kyb.setUpdatedAt(DbTime.now(clock));
        organisationProductRepository.save(kyb);

        merchant.setStatus(StatusCodes.ACTIVE);
        merchant.setUpdatedAt(DbTime.now(clock));
        organisationRepository.save(merchant);
    }

    private void reject(final OrganisationProduct kyb, final String reason) {
        kyb.setStatus(StatusCodes.REJECTED);
        kyb.setStatusDescription(reason);
        kyb.setUpdatedAt(DbTime.now(clock));
        organisationProductRepository.save(kyb);
    }

    private void recordAudit(final long merchantId, final boolean approved, final String oldKybStatus, final String newKybStatus,
                             final AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(approved ? AuditAction.KYB_APPROVED : AuditAction.KYB_REJECTED)
                .aboutMerchant(merchantId)
                .oldValues(Map.of(AuditFields.KYB_STATUS, oldKybStatus))
                .newValues(Map.of(AuditFields.KYB_STATUS, newKybStatus))
                .build());
    }
}
