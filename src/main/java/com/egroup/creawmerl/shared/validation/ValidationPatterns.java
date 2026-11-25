package com.egroup.creawmerl.shared.validation;

/** Regular expressions shared by request bodies' {@code @Pattern} checks. */
public final class ValidationPatterns {

    /** Letters, digits, dot, dash and underscore; no {@code @}, so a username can't look like an email. */
    public static final String USERNAME = "[A-Za-z0-9._-]{3,60}";
    public static final String PHONE = "\\+?[0-9]{9,12}";
    /** An external contact's phone number (portal contract, Partner professionals): digits, spaces, {@code + - ( )}; never a masked value. */
    public static final String CONTACT_PHONE = "[0-9+\\-() ]{3,30}";
    /** {@link #CONTACT_PHONE}, or an empty string to clear it in a PATCH. */
    public static final String CONTACT_PHONE_OR_EMPTY = "([0-9+\\-() ]{3,30})?";
    /** No masked characters ({@code *}, {@code •}): a client must send the full value back, never what it was shown. */
    public static final String NOT_MASKED = "[^*•]*";
    /** A phone number, or an empty string to clear it in a PATCH. */
    public static final String PHONE_OR_EMPTY = "(\\+?[0-9]{9,12})?";
    /** Any text with at least one non-space character: for required fields that a PATCH may leave out. */
    public static final String NOT_BLANK = "(?s).*\\S.*";
    /** Role, permission and module codes. */
    public static final String UPPER_SNAKE_CODE = "[A-Z][A-Z0-9_]*";
    public static final String UUID = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";
    /** A 6-digit sign-in or reset code. */
    public static final String SIX_DIGIT_CODE = "[0-9]{6}";

    private ValidationPatterns() {
    }
}
