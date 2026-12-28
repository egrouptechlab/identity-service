package com.stride.identity.platform.accesscontrol;

import java.util.Set;
import lombok.experimental.UtilityClass;

/**
 * The role codes the roles and permissions editor must leave alone: {@link #PSP_SUPER_ADMIN} and
 * a handful of legacy/marker codes that predate the editor. Every other code is editable,
 * including one the editor itself just created — this is a denylist, not an allowlist, so a new
 * role never comes back locked just for being unrecognised.
 */
@UtilityClass
public class EditableRoles {

    public static final String PSP_SUPER_ADMIN = "PSP_SUPER_ADMIN";

    private static final Set<String> LOCKED_CODES = Set.of(
            PSP_SUPER_ADMIN,
            "STAFF_ADMIN",
            "FINANCE_TEAM",
            "COLLECTION_TEAM",
            "PAYOUT_TEAM");

    /** Whether {@code code} is locked: {@code PSP_SUPER_ADMIN} or one of the legacy/marker codes. */
    public static boolean isLocked(String code) {
        return LOCKED_CODES.contains(code);
    }
}
