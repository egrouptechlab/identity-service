package com.egroup.creawmerl.platform.enrolment.model;

import java.util.Map;
import java.util.Optional;

/**
 * Where an enrolment stands in its pillar's programme, stored by name in {@code enrollment.enrollment_status}
 * (the {@code ENROLMENT_STATUS} list). Each pillar uses its own few values; a pillar without a first status
 * (Leadership, WROs) leaves the column empty. A constant that rows use is never removed.
 */
public enum EnrollmentStatus {
    OPEN,
    CLOSED,
    PENDING,
    APPROVED,
    ACTIVE;

    /** The status a new enrolment starts in, by pillar code (mobile contract, Enrolments). */
    private static final Map<String, EnrollmentStatus> FIRST_BY_PILLAR = Map.of(
            "VAWG", OPEN, "WEE", PENDING, "SRHR", ACTIVE);

    /** The first status of the pillar with {@code pillarCode}; empty for a pillar that doesn't use statuses. */
    public static Optional<EnrollmentStatus> firstFor(final String pillarCode) {
        return Optional.ofNullable(FIRST_BY_PILLAR.get(pillarCode));
    }
}
