package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

/** The answers of the app's {@code VAWG_LEGAL} form. The advocate, when given, is a partner professional. */
@Getter
@Builder
@Jacksonized
public class LegalCaseAnswersDto {

    @NotNull
    private final CaseType caseType;

    @Valid
    private final PersonPickDto advocate;

    private final String notes;
}
