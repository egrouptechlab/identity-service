package com.stride.identity.shared.util;

import lombok.experimental.UtilityClass;

/** Hides most of a phone number or email, for responses and messages that must not show it in full. */
@UtilityClass
public class ContactMasker {

    private static final int VISIBLE_PHONE_DIGITS = 3;
    private static final int MASKED_PHONE_DIGITS = 3;

    /**
     * A phone number with the three digits before its last three starred ({@code 254712345678} ->
     * {@code 254712***678}, {@code 0712345678} -> {@code 0712***678}), matching the format used
     * across the other PSP services. Six digits or fewer are masked whole. {@code null} stays
     * {@code null}.
     */
    public static String maskPhone(String phone) {
        if (phone == null) {
            return null;
        }
        int keptPrefix = phone.length() - VISIBLE_PHONE_DIGITS - MASKED_PHONE_DIGITS;
        if (keptPrefix < 0) {
            return "*".repeat(phone.length());
        }
        return phone.substring(0, keptPrefix) + "*".repeat(MASKED_PHONE_DIGITS)
                + phone.substring(phone.length() - VISIBLE_PHONE_DIGITS);
    }

    /** An email with all but the first one or two characters of its name starred, or {@code null} when blank. */
    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        int atIndex = email.indexOf('@');
        if (atIndex < 1) {
            return "*****";
        }
        int visibleLength = atIndex > 2 ? 2 : 1;
        return email.substring(0, visibleLength) + "*****" + email.substring(atIndex);
    }
}
