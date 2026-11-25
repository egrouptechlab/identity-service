package com.egroup.creawmerl.shared.dto;

/**
 * One entry of the envelope's {@code errors} array on a 422.
 *
 * @param field   the request key, or a path for nested keys ({@code answers.riskLevel}, {@code members[2].name})
 * @param code    a short machine code for the problem, e.g. {@code REQUIRED}, {@code INVALID}, {@code DUPLICATE}
 * @param message text safe to show the user
 */
public record FieldErrorDto(String field, String code, String message) {

    public static final String REQUIRED = "REQUIRED";
    public static final String INVALID = "INVALID";
    public static final String TOO_LONG = "TOO_LONG";
    public static final String UNKNOWN_FIELD = "UNKNOWN_FIELD";
    public static final String DUPLICATE = "DUPLICATE";
}
