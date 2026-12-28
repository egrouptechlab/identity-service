package com.stride.identity.platform.accesscontrol;

import java.util.Set;
import lombok.experimental.UtilityClass;

/**
 * The role codes the roles and permissions editor may change. A role outside this set is locked,
 * as is {@link #PSP_SUPER_ADMIN}, so the editor can never alter the super-admin role or a legacy one.
 */
@UtilityClass
public class EditableRoles {

    public static final String PSP_SUPER_ADMIN = "PSP_SUPER_ADMIN";

    private static final Set<String> EDITABLE_CODES = Set.of(
            "PSP_CEO",
            "PSP_COO",
            "PSP_CBO",
            "PSP_FINANCE",
            "PSP_ADMIN",
            "PSP_PAYOUT",
            "PSP_COLLECTIONS",
            "PSP_ONBOARDING",
            "MERCHANT_VIEWER",
            "MERCHANT_MAKER",
            "MERCHANT_CHECKER",
            "MERCHANT_ADMIN");

    /** Whether {@code code} is locked: {@code PSP_SUPER_ADMIN}, or any code outside the editable set. */
    public static boolean isLocked(String code) {
        return PSP_SUPER_ADMIN.equals(code) || !EDITABLE_CODES.contains(code);
    }
}
