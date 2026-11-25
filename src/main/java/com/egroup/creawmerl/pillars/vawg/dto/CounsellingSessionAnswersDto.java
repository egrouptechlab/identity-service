package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;

/** The answers of the app's {@code VAWG_COUNSELLING_SESSION} form; without {@code sessionType} the server picks it. */
@Getter
@Builder
@Jacksonized
public class CounsellingSessionAnswersDto {

    @NotNull
    private final LocalDate sessionDate;

    private final CounsellingSessionType sessionType;

    @NotNull
    @Valid
    private final PersonPickDto counsellor;

    private final String sessionNotes;
}
