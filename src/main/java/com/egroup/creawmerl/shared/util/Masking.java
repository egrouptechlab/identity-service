package com.egroup.creawmerl.shared.util;

import lombok.experimental.UtilityClass;

/**
 * Masks contact details and ID numbers, in the contract's style: {@code 0711***344},
 * {@code ju*****@creaw.org} and {@code 30***456}. The email mask hides the length of the hidden part.
 */
@UtilityClass
public class Masking {

    private static final String HIDDEN = "*****";
    private static final String THREE_HIDDEN = "***";
    /** Shorter values would show more than they hide, so they are hidden entirely. */
    private static final int MIN_PARTLY_SHOWN_LENGTH = 7;

    /** The reset request's phone mask: the same for every address, so it reveals nothing. */
    public static final String GENERIC_PHONE = "07********";

    /** {@code 0711203344} → {@code 0711***344}: only the three digits before the last three are hidden. */
    public String maskPhone(final String phone) {
        if (phone == null || phone.isBlank()) return null;
        return hideMiddleThree(phone.replaceAll("[^0-9+]", ""));
    }

    /** {@code judy.mwangi@creaw.org} → {@code ju*****@creaw.org}. */
    public String maskEmail(final String email) {
        if (email == null || email.isBlank()) return null;
        int atIndex = email.indexOf('@');
        if (atIndex < 1) return HIDDEN;
        String localPart = email.substring(0, atIndex);
        String visible = localPart.length() > 2 ? localPart.substring(0, 2) : localPart.substring(0, 1);
        return visible + HIDDEN + email.substring(atIndex);
    }

    /** {@code 30123456} → {@code 30***456}: only the three characters before the last three are hidden. */
    public String maskIdNumber(final String idNumber) {
        if (idNumber == null || idNumber.isBlank()) return null;
        return hideMiddleThree(idNumber.trim());
    }

    /** Hides the three characters before the last three; a value too short to keep any is all hidden. */
    private String hideMiddleThree(final String value) {
        if (value.length() < MIN_PARTLY_SHOWN_LENGTH) return THREE_HIDDEN;
        int hiddenStart = value.length() - 6;
        return value.substring(0, hiddenStart) + THREE_HIDDEN + value.substring(hiddenStart + 3);
    }
}
