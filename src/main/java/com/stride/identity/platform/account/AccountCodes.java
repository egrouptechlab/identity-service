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
    /** The back-office dashboard channel, the only channel a back-office user's access is set for. */
    public static final String BACK_OFFICE_CHANNEL = "BACK_OFFICE";
    /** The merchant portal dashboard channel, the only channel a merchant user's access is set for. */
    public static final String MERCHANT_PORTAL_CHANNEL = "MERCHANT_PORTAL";
}
