package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.CheckOutcome;
import com.stride.onboarding.merchant.dto.KybCheckRequest;
import com.stride.onboarding.merchant.dto.MerchantProfileDto;
import com.stride.onboarding.merchant.mapper.KybCheckMapper;
import com.stride.onboarding.merchant.model.KybCheckCodes;
import com.stride.onboarding.merchant.model.KycCheck;
import com.stride.onboarding.merchant.model.KycDocument;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.repository.KycCheckRepository;
import com.stride.onboarding.merchant.repository.KycDocumentRepository;
import com.stride.onboarding.merchant.repository.OrganisationPersonRepository;
import com.stride.onboarding.shared.audit.AuditAction;
import com.stride.onboarding.shared.audit.AuditFields;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.audit.Auditable;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.dto.AuditEntry;
import com.stride.onboarding.shared.exception.ValidationException;
import com.stride.onboarding.shared.util.DbTime;
import com.stride.onboarding.shared.validation.ReasonValidator;
import java.time.Clock;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code POST /merchants/{id}/checks} (ONB-04): records a KYB check on the merchant, one of its
 * people, or one of its documents. In {@code MANUAL} mode a staff member gives the result and a
 * note; in {@code RUN} mode the configured {@link CheckProvider} decides.
 */
@Service
@RequiredArgsConstructor
public class MerchantCheckService {

    private final MerchantLookup merchantLookup;
    private final OrganisationPersonRepository organisationPersonRepository;
    private final KycDocumentRepository kycDocumentRepository;
    private final KycCheckRepository kycCheckRepository;
    private final CheckProvider checkProvider;
    private final MerchantProfileService profileService;
    private final KybCheckMapper checkMapper;
    private final AuditWriter auditWriter;
    private final Clock clock;

    /** A check's provider, result and optional note, before it is saved. */
    private record CheckResult(String provider, String result, String note) {
    }

    @Auditable
    @Transactional
    public MerchantProfileDto record(final long merchantId, final KybCheckRequest request, final AccessSession actor) {
        merchantLookup.require(merchantId);
        requireSubjectBelongsToMerchant(merchantId, request.subjectType(), request.subjectId());
        CheckResult result = switch (request.mode()) {
            case KybCheckCodes.MANUAL -> manualResult(request);
            case KybCheckCodes.RUN -> providerResult(request);
            default -> throw ValidationException.field("mode", "Use " + KybCheckCodes.MANUAL + " or " + KybCheckCodes.RUN + ".");
        };
        KycCheck check = kycCheckRepository.saveAndFlush(checkMapper.toNewCheck(merchantId, request, result.provider(), result.result(),
                result.note(), DbTime.now(clock)));
        recordAudit(merchantId, check, actor);
        return profileService.get(merchantId);
    }

    private void requireSubjectBelongsToMerchant(final long merchantId, final String subjectType, final long subjectId) {
        if (subjectId <= 0) {
            throw ValidationException.field("subject_id", "Choose a valid subject.");
        }
        switch (subjectType) {
            case MerchantCodes.ORGANISATION -> {
                if (subjectId != merchantId) throw ValidationException.field("subject_id", "Choose this merchant.");
            }
            case MerchantCodes.PERSON -> {
                if (!isLinkedPerson(merchantId, subjectId)) throw ValidationException.field("subject_id", "Choose a linked person.");
            }
            case MerchantCodes.DOCUMENT -> requireMerchantDocument(merchantId, subjectId);
            default -> throw ValidationException.field("subject_type", "Use ORGANISATION, PERSON or DOCUMENT.");
        }
    }

    /** A document belongs to the merchant directly, or to one of its linked people. */
    private void requireMerchantDocument(final long merchantId, final long documentId) {
        KycDocument document = kycDocumentRepository.findByIdAndDeletedFalse(documentId).orElse(null);
        boolean belongsToMerchant = document != null && (document.getOrganisationId() != null
                ? document.getOrganisationId() == merchantId
                : document.getPersonId() != null && isLinkedPerson(merchantId, document.getPersonId()));
        if (!belongsToMerchant) {
            throw ValidationException.field("subject_id", "Choose this merchant's document.");
        }
    }

    private boolean isLinkedPerson(final long merchantId, final long personId) {
        return organisationPersonRepository.existsByOrganisationIdAndPerson_IdAndDeletedFalse(merchantId, personId);
    }

    private static CheckResult manualResult(final KybCheckRequest request) {
        if (!KybCheckCodes.RESULTS.contains(request.result())) {
            throw ValidationException.field("result", "Choose a check result.");
        }
        String note = ReasonValidator.requireReason("note", request.note());
        return new CheckResult(KybCheckCodes.MANUAL, request.result(), note);
    }

    private CheckResult providerResult(final KybCheckRequest request) {
        if (request.result() != null || request.note() != null) {
            throw ValidationException.field("mode", "Leave result and note empty when running a provider check.");
        }
        CheckOutcome outcome = checkProvider.run(request.subjectType(), request.subjectId());
        if (!KybCheckCodes.RESULTS.contains(outcome.result())) {
            throw new IllegalStateException("Check provider returned an unknown result");
        }
        return new CheckResult(outcome.provider(), outcome.result(), null);
    }


    private void recordAudit(final long merchantId, final KycCheck check, final AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(AuditAction.CHECK_RECORDED)
                .aboutMerchant(merchantId)
                .newValues(Map.of(AuditFields.CHECK_ID, check.getId(), AuditFields.RESULT, check.getResult()))
                .build());
    }
}
