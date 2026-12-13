package com.stride.identity.shared.validation;

import com.stride.identity.shared.exception.ValidationException;
import lombok.experimental.UtilityClass;

/**
 * The one rule every "reason" or "note" field shares: rejecting, suspending, revoking or noting
 * something needs a short human explanation of 3 to 255 characters.
 */
@UtilityClass
public class ReasonValidator {

    public static final int MIN_LENGTH = 3;
    public static final int MAX_LENGTH = 255;

    /**
     * @return the reason without surrounding spaces
     * @throws ValidationException when the reason is missing, too short or too long
     */
    public static String requireReason(final String field, final String reason) {
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.length() < MIN_LENGTH || trimmed.length() > MAX_LENGTH) {
            throw ValidationException.field(field, "Give a " + field + " from " + MIN_LENGTH + " to " + MAX_LENGTH + " characters.");
        }
        return trimmed;
    }
}
