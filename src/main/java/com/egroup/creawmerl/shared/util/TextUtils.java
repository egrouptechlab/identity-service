package com.egroup.creawmerl.shared.util;

/** Small text helpers shared by request handling. */
public final class TextUtils {

    private TextUtils() {
    }

    /** {@code value} trimmed, or {@code null} when it is {@code null} or blank. */
    public static String trimToNull(final String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
