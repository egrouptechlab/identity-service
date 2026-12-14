package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.MerchantSyncRequest;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.paymentservice.PaymentServiceClient;
import com.stride.identity.platform.paymentservice.PaymentServiceSettings;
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
 * retried; the merchant's next change sends it again.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MerchantSyncService {
    private static final String MERCHANTS_PATH = "/internal/identity/merchants/";

    private final MerchantMapper merchantMapper;
    private final PaymentServiceSettings paymentServices;
    private final PaymentServiceClient paymentServiceClient;
    private final ApplicationEventPublisher events;

    /** Reads the merchant now, inside the caller's transaction, and sends it after that transaction commits. */
    @Transactional
    public void sendAfterCommit(final Organisation merchant) {
        events.publishEvent(merchantMapper.toSyncRequest(merchant));
    }

    /** Sends the merchant read by {@link #sendAfterCommit} to each service; a rolled-back change never gets here. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(final MerchantSyncRequest request) {
        String path = MERCHANTS_PATH + request.getOrganisationId();
        Map<String, String> results = new LinkedHashMap<>();
        results.put("collection", paymentServiceClient.put(paymentServices.getCollection(), path, request));
        results.put("payout", paymentServiceClient.put(paymentServices.getPayout(), path, request));
        results.put("finance", paymentServiceClient.put(paymentServices.getFinance(), path, request));
        if (results.values().stream().allMatch(PaymentServiceClient.DELIVERED::equals)) {
            log.info("[MerchantSync][Send] merchant sent: organisationId={}, identityStatus={}",
                    request.getOrganisationId(), request.getIdentityStatus());
        } else {
            log.warn("[MerchantSync][Send] merchant not sent to every service; it is sent again on its next change: "
                    + "organisationId={}, identityStatus={}, results={}",
                    request.getOrganisationId(), request.getIdentityStatus(), results);
        }
    }
}
