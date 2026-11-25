package com.egroup.creawmerl.platform.participants.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDate;
import java.time.Period;

/**
 * A participant's age range, stored by name in {@code participant.age_bracket}. Field staff often
 * know the range but not the date of birth, so the bracket is kept even when the date is unknown.
 */
@Getter
@RequiredArgsConstructor
public enum AgeBracket {

    AGE_UNDER_10("Under 10", 0, 9),
    AGE_10_14("10–14", 10, 14),
    AGE_15_19("15–19", 15, 19),
    AGE_20_24("20–24", 20, 24),
    AGE_25_29("25–29", 25, 29),
    AGE_30_34("30–34", 30, 34),
    AGE_35_39("35–39", 35, 39),
    AGE_40_49("40–49", 40, 49),
    AGE_50_PLUS("50+", 50, Integer.MAX_VALUE);

    /** The name shown in {@code /references}. */
    private final String label;
    private final int minAge;
    private final int maxAge;

    /** The bracket a person born on {@code dateOfBirth} is in on {@code today}. */
    public static AgeBracket of(final LocalDate dateOfBirth, final LocalDate today) {
        int age = Period.between(dateOfBirth, today).getYears();
        for (AgeBracket bracket : values()) {
            if (age >= bracket.minAge && age <= bracket.maxAge) {
                return bracket;
            }
        }
        return AGE_UNDER_10;
    }
}
