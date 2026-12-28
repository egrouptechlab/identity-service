package com.stride.identity.platform.accesscontrol;

import java.util.Set;
import lombok.experimental.UtilityClass;

/**
 * The role codes the roles and permissions editor must leave alone: {@link #BACKOFFICE_SUPER_ADMIN}, a
 * handful of legacy/marker codes that predate the editor, and every MERCHANT-audience role (code
 * prefix {@link #MERCHANT_ROLE_PREFIX}, the same convention {@code UserService} uses to tell the
 * audiences apart). The editor covers back-office (STAFF) roles only, so merchant roles stay
 * read-only on every route, not just in the portal. Every other code is editable, including one
 * the editor itself just created — this is a denylist, not an allowlist, so a new role never comes
 * back locked just for being unrecognised.
 */
@UtilityClass
public class EditableRoles {

    public static final String BACKOFFICE_SUPER_ADMIN = "BACKOFFICE_SUPER_ADMIN";

    /** The code prefix of a MERCHANT-audience role, e.g. {@code MERCHANT_ADMIN}. */
    public static final String MERCHANT_ROLE_PREFIX = "MERCHANT_";

    private static final Set<String> LOCKED_CODES = Set.of(
            BACKOFFICE_SUPER_ADMIN,
            "STAFF_ADMIN",
            "FINANCE_TEAM",
            "COLLECTION_TEAM",
            "PAYOUT_TEAM");

    /**
     * Whether {@code code} is locked: {@code BACKOFFICE_SUPER_ADMIN}, one of the legacy/marker codes, or
     * any MERCHANT-audience role.
     */
    public static boolean isLocked(String code) {
        return LOCKED_CODES.contains(code) || isMerchantRole(code);
    }

    /** Whether {@code code} names a MERCHANT-audience role rather than a back-office one. */
    public static boolean isMerchantRole(String code) {
        return code != null && code.startsWith(MERCHANT_ROLE_PREFIX);
    }
}
