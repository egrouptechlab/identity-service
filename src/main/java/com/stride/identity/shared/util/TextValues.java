package com.stride.identity.shared.util;

import java.util.Locale;
import lombok.experimental.UtilityClass;

//TODO: this class need a better descriptive noun name that is understandable
/** Null-safe helpers for cleaning text that arrives in a request. */
@UtilityClass
public class TextValues {

    /** {@code value} without surrounding spaces, or {@code null} when it is {@code null}. */
    public static String trimOrNull(final String value) {
        return value == null ? null : value.trim();
    }

    /** {@code value} trimmed and in lower case, or {@code null}. Used for emails. */
    public static String lowerCaseOrNull(final String value) {
        return value == null ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    /** An ID number with every space removed and in upper case, or {@code null}. */
    public static String normaliseIdNumber(final String value) {
        return value == null ? null : value.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    /** A phone number with all but its last four digits starred, or {@code null}. */
    public static String maskPhone(final String phone) {
        if (phone == null) {
            return null;
        }
        return phone.length() <= 4 ? "****" : "*".repeat(phone.length() - 4) + phone.substring(phone.length() - 4);
    }

    /** An email with all but the first one or two characters of its name starred, or {@code null} when blank. */
    public static String maskEmail(final String email) {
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
