package com.stride.identity.shared.util;

import lombok.experimental.UtilityClass;

/** Hides most of a phone number or email, for responses and messages that must not show it in full. */
@UtilityClass
public class ContactMasker {

    /** A phone number with all but its last four digits starred, or {@code null}. */
    public static String maskPhone(String phone) {
        if (phone == null) {
            return null;
        }
        return phone.length() <= 4 ? "****" : "*".repeat(phone.length() - 4) + phone.substring(phone.length() - 4);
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
