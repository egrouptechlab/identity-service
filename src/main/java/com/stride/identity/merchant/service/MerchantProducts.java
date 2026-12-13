package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.MerchantFeature;

import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.platform.organisation.OrganisationProduct;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;

/**
 * A merchant's {@code organisation_product} rows mean two things: the KYB row
 * ({@code psp}/{@code MERCHANT}) and one row per {@link MerchantFeature}. Rows for any other
 * product are neither, and are ignored. These helpers tell them apart.
 */
@UtilityClass
class MerchantProducts {

    static boolean isKyb(final OrganisationProduct product) {
        return MerchantCodes.PSP_PRODUCT.equals(product.getProduct().getCode())
                && MerchantCodes.MERCHANT_ROLE.equals(product.getProductRole());
    }

    /** A merchant feature row (Collection, Payout); KYB and every other product are not. */
    static boolean isFeature(final OrganisationProduct product) {
        return MerchantFeature.fromProductCode(product.getProduct().getCode()).isPresent();
    }

    /** The feature a feature row is for; call only for rows {@link #isFeature} accepts. */
    static MerchantFeature featureOf(final OrganisationProduct product) {
        return MerchantFeature.fromProductCode(product.getProduct().getCode()).orElseThrow();
    }

    static Optional<OrganisationProduct> findKyb(final List<OrganisationProduct> products) {
        return products.stream().filter(MerchantProducts::isKyb).findFirst();
    }

    static List<OrganisationProduct> features(final List<OrganisationProduct> products) {
        return products.stream().filter(MerchantProducts::isFeature).toList();
    }
}
