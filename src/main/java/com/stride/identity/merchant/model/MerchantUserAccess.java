package com.stride.identity.merchant.model;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/** What one merchant user may do at the merchant, and whether sign-in is locked for them. */
@Value
@Builder
public class MerchantUserAccess {
    List<String> roleCodes;
    List<String> permissionCodes;
    boolean locked;
    /** The user's {@code MERCHANT_PORTAL} channel access status; null when never granted. */
    String portalAccessStatus;
    String portalAccessStatusDescription;
}
