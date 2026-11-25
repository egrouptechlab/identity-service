package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.fasterxml.jackson.annotation.JsonAnyGetter;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.Map;

/**
 * One row of a pillar's enrolment register on the portal ({@code /pillars/:pillar/enrolments}): the row, who
 * is enrolled ({@code recordName}), the current stage with the date it was reached, and the pillar module's own
 * fields (VAWG's counselling, legal-case and mediation summary).
 */
@Getter
@Builder
public class PillarEnrollmentResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final String statusDescription;
    private final boolean deleted;
    private final Integer pillarId;
    private final Integer participantId;
    private final String participantName;
    private final String participantCreawId;
    private final Integer organisationId;
    private final String organisationName;
    private final String recordName;
    private final String entryCategory;
    private final EnrollmentStatus enrollmentStatus;
    private final Integer currentStageId;
    private final String currentStage;
    private final Instant currentStageDate;
    private final Map<String, Object> answers;
    private final Instant enrolledAt;
    private final Integer enrolledBy;
    private final Instant lastActivityAt;

    /** The pillar module's fields, written as fields of the row itself. */
    @Getter(AccessLevel.NONE)
    private final Map<String, Object> pillarFields;

    @JsonAnyGetter
    public Map<String, Object> getPillarFields() {
        return pillarFields == null ? Map.of() : pillarFields;
    }
}
