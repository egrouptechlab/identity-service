package com.egroup.creawmerl.platform.enrolment.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** A pillar's live enrolments, counted for its summary; the other pillar modules count their records by these ids. */
@Getter
@Builder
public class PillarEnrollmentMetricsDto {
    private final List<Integer> enrollmentIds;
    /** Live enrolments whose {@code enrollment_status} is {@code OPEN}. */
    private final List<Integer> openEnrollmentIds;
    /** Live enrolments whose {@code enrollment_status} is not {@code CLOSED}, a missing status included. */
    private final long active;
    private final Set<Integer> participantIds;
    private final Set<Integer> organisationIds;
    /** Live enrolments currently at each stage, by stage id. */
    private final Map<Integer, Long> countsByStage;

    public long getTotal() {
        return enrollmentIds.size();
    }
}
