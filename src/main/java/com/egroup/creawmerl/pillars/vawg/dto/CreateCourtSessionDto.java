package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;

/** A court sitting to log ({@code POST /pillars/vawg/court-sessions}): the {@code vawg_court_sessions} columns a client sets. */
@Getter
@Builder
@Jacksonized
public class CreateCourtSessionDto {

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer legalCaseId;

    @NotNull(message = UserMessages.REQUIRED)
    private final CourtSessionType sessionType;

    @NotNull(message = UserMessages.REQUIRED)
    private final LocalDate sessionDate;

    @NotNull(message = UserMessages.REQUIRED)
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
