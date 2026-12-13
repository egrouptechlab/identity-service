package com.stride.identity.merchant.model;

import com.stride.identity.platform.accesscontrol.Role;

import java.util.Set;
import lombok.experimental.UtilityClass;

/** Role and environment codes used by merchant users and API clients. */
@UtilityClass
public class MerchantAccessCodes {

    /** Roles a merchant's own users can hold. */
    public static final String MERCHANT_ADMIN = "MERCHANT_ADMIN";
    public static final String MERCHANT_CHECKER = "MERCHANT_CHECKER";
    public static final String MERCHANT_MAKER = "MERCHANT_MAKER";
    public static final String MERCHANT_VIEWER = "MERCHANT_VIEWER";
    public static final Set<String> MERCHANT_USER_ROLES = Set.of(MERCHANT_ADMIN, MERCHANT_CHECKER, MERCHANT_MAKER, MERCHANT_VIEWER);

    /** An API client may only view or prepare (make), never approve. */
    public static final Set<String> API_CLIENT_ROLES = Set.of(MERCHANT_VIEWER, MERCHANT_MAKER);

    /** API client environments. */
    public static final String SANDBOX = "SANDBOX";
    public static final String LIVE = "LIVE";
    public static final Set<String> ENVIRONMENTS = Set.of(SANDBOX, LIVE);

}
