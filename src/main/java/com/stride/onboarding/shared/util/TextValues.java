package com.stride.onboarding.shared.util;

import java.util.Locale;

/** Null-safe helpers for cleaning text that arrives in a request. */
public final class TextValues {

    private TextValues() {
    }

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
}
