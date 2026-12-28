package com.stride.identity.platform.accesscontrol;

import lombok.experimental.UtilityClass;
import org.springframework.security.core.Authentication;

/**
 * The {@code @PreAuthorize} expression for every permission code the spec names, so a route's
 * permission is written once and never mistyped:
 *
 * <pre>{@code @PreAuthorize(Permissions.CAN_VIEW_MERCHANT)}</pre>
 */
@UtilityClass
public class Permissions {

    public static final String MERCHANT_VIEW = "backoffice.merchant.view";
    public static final String MERCHANT_EDIT = "backoffice.merchant.edit";
    public static final String KYB_REVIEW = "backoffice.kyb.review";
    public static final String KYB_APPROVE = "backoffice.kyb.approve";
    public static final String MERCHANT_SYNC = "backoffice.merchant.sync";
    public static final String REFERENCE_SYNC = "REFERENCE_SYNC";
    /** Manage back-office users. The stored code keeps its original {@code staff} name. */
    public static final String USERS_MANAGE = "backoffice.staff.manage";
    public static final String MERCHANT_USER_MANAGE = "merchant.user.manage";
    public static final String AUDIT_VIEW = "backoffice.audit.view";
    public static final String ROLE_MANAGE = "backoffice.role.manage";

    public static final String CAN_VIEW_MERCHANT = "hasAuthority('" + MERCHANT_VIEW + "')";
    public static final String CAN_EDIT_MERCHANT = "hasAuthority('" + MERCHANT_EDIT + "')";
    public static final String CAN_REVIEW_KYB = "hasAuthority('" + KYB_REVIEW + "')";
    public static final String CAN_APPROVE_KYB = "hasAuthority('" + KYB_APPROVE + "')";
    public static final String CAN_SYNC_MERCHANT = "hasAuthority('" + MERCHANT_SYNC + "')";
    public static final String CAN_SYNC_REFERENCE = "hasAuthority('" + REFERENCE_SYNC + "')";
    public static final String CAN_MANAGE_USERS = "hasAuthority('" + USERS_MANAGE + "')";
    public static final String CAN_VIEW_AUDIT = "hasAuthority('" + AUDIT_VIEW + "')";
    public static final String CAN_MANAGE_ROLES = "hasAuthority('" + ROLE_MANAGE + "')";
    public static final String CAN_MANAGE_MERCHANT_USER = CAN_EDIT_MERCHANT + " or hasAuthority('" + MERCHANT_USER_MANAGE + "')";
    /** Whether the signed-in caller holds {@code code}, for a rule that a route annotation can't express alone. */
    public static boolean granted(Authentication authentication, String code) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> code.equals(authority.getAuthority()));
    }

    public static final String CAN_LIST_MERCHANT_USER = CAN_VIEW_MERCHANT + " or hasAuthority('" + MERCHANT_USER_MANAGE + "')";

}
