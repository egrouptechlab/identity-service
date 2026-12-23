package com.stride.identity.merchant.service;

import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.shared.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Loads a merchant that has not been deleted, or answers 404. Every merchant route starts here. */
@Component
@RequiredArgsConstructor
public class MerchantLookup {

    public static final String MERCHANT_NOT_FOUND = "Merchant not found.";

    private final OrganisationRepository organisationRepository;

    public Organisation require(long merchantId) {
        return organisationRepository.findByIdAndDeletedFalse(merchantId)
                .orElseThrow(() -> new NotFoundException(MERCHANT_NOT_FOUND));
    }

    /** The merchant with its country and currency loaded, for a caller with no open transaction. */
    public Organisation requireWithCountry(long merchantId) {
        return organisationRepository.findByIdAndDeletedFalseWithCountry(merchantId)
                .orElseThrow(() -> new NotFoundException(MERCHANT_NOT_FOUND));
    }

}
