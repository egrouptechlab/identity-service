package com.stride.identity.platform.account;

import lombok.experimental.UtilityClass;

/** Stored code values for user accounts and their channel access. */
@UtilityClass
public class AccountCodes {
    /**
     * {@code user_account.user_type} of a back-office user. The stored value is still {@code STAFF}:
     * the portal and existing rows depend on it.
     */
    public static final String BACK_OFFICE_USER_TYPE = "STAFF";
    /**
     * {@code user_account.user_type} of a merchant user. The stored value is still {@code MERCHANT},
     * matching {@code merchant.model.MerchantCodes.MERCHANT_ROLE}; kept here too so platform code
     * doesn't have to depend on the merchant feature module to check it.
     */
    public static final String MERCHANT_USER_TYPE = "MERCHANT";
    /** The back-office dashboard channel, the only channel a back-office user's access is set for. */
    public static final String BACK_OFFICE_CHANNEL = "BACK_OFFICE";
    /** The merchant portal dashboard channel, the only channel a merchant user's access is set for. */
    public static final String MERCHANT_PORTAL_CHANNEL = "MERCHANT_PORTAL";
}
