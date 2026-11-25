package com.egroup.creawmerl.platform.programmes.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;
import java.time.LocalDate;

@Getter
@Builder
@Jacksonized
public class WeeGroupTrainingSessionAnswersDto {
    @NotNull
    private final LocalDate sessionDate;

    @NotBlank
    @Pattern(regexp = "FINANCIAL_LITERACY|BUSINESS_SKILLS|DIGITAL_MARKETING|SAVINGS_CREDIT")
    private final String trainingModule;

    @NotBlank
    @Size(max = 60)
    private final String topic;

    @NotNull
    @Valid
    private final SessionFacilitatorDto trainer;

    @Size(max = 160)
    private final String venue;

    @Pattern(regexp = "ONE_HOUR|TWO_HOURS|HALF_DAY|FULL_DAY")
    private final String duration;
}
