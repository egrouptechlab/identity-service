package com.stride.onboarding.merchant.model;

import java.util.Set;

/** Product, subject and decision values shared by merchant workflows. */
public final class MerchantCodes {

    /** {@code product.code} of the KYB row; every other product is a feature (Collection, Payout). */
    public static final String PSP_PRODUCT = "psp";
    /** {@code product_role}/{@code user_type}/{@code client_type} for a merchant. */
    public static final String MERCHANT_ROLE = "MERCHANT";

    /** What a document or check is about. */
    public static final String ORGANISATION = "ORGANISATION";
    public static final String PERSON = "PERSON";
    public static final String DOCUMENT = "DOCUMENT";
    public static final Set<String> DOCUMENT_OWNER_TYPES = Set.of(ORGANISATION, PERSON);

    /** KYB decisions. */
    public static final String APPROVE = "APPROVE";
    public static final String REJECT = "REJECT";

    private MerchantCodes() {
    }
}
