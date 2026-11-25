package com.stride.identity.merchant.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * The features a merchant can have, and the {@code product.code} each is stored under. The API
 * names a feature {@code COLLECTION}; the database row points at product {@code PSP_COLLECTION}.
 *
 * <p>Only these products are merchant features. The {@code product} table also holds other
 * products ({@code lms}, {@code remittance}...) that are none of this module's business, so
 * {@link #fromProductCode} returns empty for them rather than failing.</p>
 */
public enum MerchantFeature {
    COLLECTION("PSP_COLLECTION"),
    PAYOUT("PSP_PAYOUT");

    private final String productCode;

    MerchantFeature(final String productCode) {
        this.productCode = productCode;
    }

    /** The {@code product.code} this feature is stored under. */
    public String productCode() {
        return productCode;
    }

    /** The feature stored under {@code productCode}, or empty when that product isn't a merchant feature. */
    public static Optional<MerchantFeature> fromProductCode(final String productCode) {
        return Arrays.stream(values()).filter(feature -> feature.productCode.equals(productCode)).findFirst();
    }
}
