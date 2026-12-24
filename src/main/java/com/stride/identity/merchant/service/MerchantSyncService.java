package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.MerchantSyncRequest;
import com.stride.identity.merchant.dto.MerchantSyncResult;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.paymentservice.PaymentServiceClient;
import com.stride.identity.platform.paymentservice.PaymentServiceSettings;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.ValidationException;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends a merchant to Collection, Payout and Finance through their REST APIs
 * ({@code PUT /internal/identity/merchants/{organisationId}}) once the change that needs it has committed,
 * so a rolled-back change sends nothing. A failed call is logged with the service and result and is not
 * retried; the merchant's next change sends it again. The back office can also force a resend on demand
 * through {@link #resync}, which is always audited before any network call starts, and refuses a
 * merchant that hasn't passed KYB approval yet.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MerchantSyncService {
    private static final String MERCHANTS_PATH = "/internal/identity/merchants/";

    private final MerchantMapper merchantMapper;
    private final MerchantLookup merchantLookup;
    private final PaymentServiceSettings paymentServices;
    private final PaymentServiceClient paymentServiceClient;
    private final ApplicationEventPublisher events;
    private final AuditWriter auditWriter;

    /** Reads the merchant now, inside the caller's transaction, and sends it after that transaction commits. */
    @Transactional
    public void sendAfterCommit(Organisation merchant) {
        events.publishEvent(merchantMapper.toSyncRequest(merchant));
    }

    /** Sends the merchant read by {@link #sendAfterCommit} to each service; a rolled-back change never gets here. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(MerchantSyncRequest request) {
        Map<String, String> results = dispatch(request);
        if (results.values().stream().allMatch(PaymentServiceClient.DELIVERED::equals)) {
            log.info("[MerchantSync][Send] merchant sent: organisationId={}, identityStatus={}", request.getOrganisationId(), request.getIdentityStatus());
        } else {
            log.warn("[MerchantSync][Send] merchant not sent to every service; it is sent again on its next change: "
                    + "organisationId={}, identityStatus={}, results={}", request.getOrganisationId(), request.getIdentityStatus(), results);
        }
    }

    /** Re-sends one merchant now, on demand, audited before any network call starts. */
    public MerchantSyncResult resync(long merchantId, AccessSession actor) {
        Organisation merchant = merchantLookup.requireWithCountry(merchantId);
        requireApproved(merchant);
        MerchantSyncRequest request = merchantMapper.toSyncRequest(merchant);
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(AuditAction.MERCHANT_SYNC_REQUESTED)
                .aboutMerchant(merchantId)
                .newValues(Map.of("identityStatus", request.getIdentityStatus()))
                .build());
        Map<String, String> results = dispatch(request);
        log.info("[MerchantSync][Resync] merchant resynced on demand: organisationId={}, identityStatus={}, results={}",
                merchantId, request.getIdentityStatus(), results);
        return new MerchantSyncResult(merchantId, results);
    }

    /** A merchant not yet through KYB approval has never been sent and can't be resent on demand either. */
    private static void requireApproved(Organisation merchant) {
        if (merchant.getStatus() == OrganisationStatus.PENDING) {
            throw new ValidationException(ErrorCode.MERCHANT_NOT_ACTIVE, "KYB must be approved before this merchant can be synced.", null);
        }
    }

    private Map<String, String> dispatch(MerchantSyncRequest request) {
        String path = MERCHANTS_PATH + request.getOrganisationId();
        Map<String, String> results = new LinkedHashMap<>();
        results.put("collection", paymentServiceClient.put(paymentServices.getCollection(), path, request));
        results.put("payout", paymentServiceClient.put(paymentServices.getPayout(), path, request));
        results.put("finance", paymentServiceClient.put(paymentServices.getFinance(), path, request));
        return results;
    }
}
