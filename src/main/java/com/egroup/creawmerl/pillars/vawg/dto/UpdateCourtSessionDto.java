package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.CourtSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionType;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;

/** A correction of a court sitting ({@code PATCH /pillars/vawg/court-sessions/:id}): the create fields except the case; {@code ""} clears a text. */
@Getter
@Builder
@Jacksonized
public class UpdateCourtSessionDto {

    private final CourtSessionType sessionType;
    private final LocalDate sessionDate;
    private final CourtSessionOutcome outcome;

    @Size(max = 255)
    private final String adjournmentReason;

    private final LocalDate nextSessionDate;

    @Size(max = 160)
    private final String courtName;

    @Size(max = 160)
    private final String presidingOfficer;

    @Size(max = 160)
    private final String attendedBy;

    private final Boolean accusedPresent;
    private final String notes;
}
