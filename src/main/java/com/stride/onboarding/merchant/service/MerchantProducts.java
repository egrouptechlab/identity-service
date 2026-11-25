package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.model.OrganisationProduct;
import java.util.List;
import java.util.Optional;

/**
 * A merchant's {@code organisation_product} rows mean two things: the KYB row
 * ({@code psp}/{@code MERCHANT}) and one row per feature (any other product). These helpers tell
 * them apart.
 */
final class MerchantProducts {

    private MerchantProducts() {
    }

    static boolean isKyb(final OrganisationProduct product) {
        return MerchantCodes.PSP_PRODUCT.equals(product.getProduct().getCode())
                && MerchantCodes.MERCHANT_ROLE.equals(product.getProductRole());
    }

    static boolean isFeature(final OrganisationProduct product) {
        return !MerchantCodes.PSP_PRODUCT.equals(product.getProduct().getCode());
    }

    static Optional<OrganisationProduct> findKyb(final List<OrganisationProduct> products) {
        return products.stream().filter(MerchantProducts::isKyb).findFirst();
    }

    static List<OrganisationProduct> features(final List<OrganisationProduct> products) {
        return products.stream().filter(MerchantProducts::isFeature).toList();
    }
}
