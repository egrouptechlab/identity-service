package com.egroup.creawmerl.reporting.service.summary;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.IsoFields;
import java.util.Arrays;
import java.util.Locale;

/** The period a pillar summary counts sessions over: the current calendar quarter or year in Nairobi, or all time. */
enum SummaryPeriod {
    QUARTER, YEAR, ALL;

    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");

    /** {@code quarter}, {@code year} or {@code all}, ignoring case; anything else is the quarter. */
    static SummaryPeriod parse(final String value) {
        return Arrays.stream(values()).filter(period -> period.name().equalsIgnoreCase(value)).findFirst().orElse(QUARTER);
    }

    static LocalDate today(final Clock clock) {
        return LocalDate.ofInstant(clock.instant(), NAIROBI);
    }

    /** The first day counted, or {@code null} for no bound. */
    LocalDate startOn(final LocalDate today) {
        return switch (this) {
            case QUARTER -> today.with(IsoFields.DAY_OF_QUARTER, 1);
            case YEAR -> today.withDayOfYear(1);
            case ALL -> null;
        };
    }

    /** The last day counted, or {@code null} for no bound. */
    LocalDate endOn(final LocalDate today) {
        return switch (this) {
            case QUARTER -> startOn(today).plusMonths(3).minusDays(1);
            case YEAR -> today.withDayOfYear(today.lengthOfYear());
            case ALL -> null;
        };
    }

    String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
