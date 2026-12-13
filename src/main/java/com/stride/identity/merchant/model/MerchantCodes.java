package com.stride.identity.merchant.model;

import lombok.experimental.UtilityClass;

/**
 * Database values that identify a merchant's rows. Closed sets of choices are enums instead:
 * {@link MerchantFeature}, {@link KybDecision}, {@link KybSubjectType}, {@link DocumentOwnerType}.
 */
@UtilityClass
public class MerchantCodes {

    /** {@code product.code} of the KYB row. Features are {@link MerchantFeature}. */
    public static final String PSP_PRODUCT = "psp";
    /** {@code product_role}/{@code user_type}/{@code client_type} for a merchant. */
    public static final String MERCHANT_ROLE = "MERCHANT";

}
