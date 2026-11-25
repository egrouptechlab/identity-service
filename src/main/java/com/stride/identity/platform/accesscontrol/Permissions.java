package com.stride.identity.platform.accesscontrol;

/**
 * The {@code @PreAuthorize} expression for every permission code the spec names, so a route's
 * permission is written once and never mistyped:
 *
 * <pre>{@code @PreAuthorize(Permissions.CAN_VIEW_MERCHANT)}</pre>
 */
public final class Permissions {

    public static final String MERCHANT_VIEW = "psp.merchant.view";
    public static final String MERCHANT_EDIT = "psp.merchant.edit";
    public static final String KYB_REVIEW = "psp.kyb.review";
    public static final String KYB_APPROVE = "psp.kyb.approve";

    public static final String CAN_VIEW_MERCHANT = "hasAuthority('" + MERCHANT_VIEW + "')";
    public static final String CAN_EDIT_MERCHANT = "hasAuthority('" + MERCHANT_EDIT + "')";
    public static final String CAN_REVIEW_KYB = "hasAuthority('" + KYB_REVIEW + "')";
    public static final String CAN_APPROVE_KYB = "hasAuthority('" + KYB_APPROVE + "')";

    private Permissions() {
    }
}
