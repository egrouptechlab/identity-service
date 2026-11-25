package com.egroup.creawmerl.platform.programmes.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;
import java.time.LocalDate;

@Getter
@Builder
@Jacksonized
public class SrhrGroupSessionAnswersDto {
    private final LocalDate sessionDate;

    @NotBlank
    @Size(max = 60)
    private final String activityType;

    @NotNull
    @Valid
    private final SessionFacilitatorDto facilitator;

    @Size(max = 160)
    private final String venue;

    @Size(max = 60)
    private final String topicArea;

    @NotBlank
    @Size(max = 200)
    private final String topic;
    private final Boolean referralsMade;
}
