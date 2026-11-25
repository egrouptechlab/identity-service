package com.egroup.creawmerl.platform.programmes.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Builder
@Jacksonized
public class CreateProgrammeGroupDto {
    @NotNull
    private final UUID clientId;

    @NotBlank
    @Size(min = 2, max = 160)
    private final String name;

    @NotBlank
    @Pattern(regexp = "YSLA|MENTORSHIP|MALE_ENGAGEMENT|HEALTH_CLUB|FINANCIAL_LITERACY|BUSINESS_SKILLS|DIGITAL_MARKETING|SAVINGS_GROUP")
    private final String typeCode;

    @Positive
    private final Integer wardId;

    @Size(max = 160)
    private final String venue;

    @NotEmpty
    private final List<@NotNull @Valid GroupMemberRequestDto> members;

    @NotNull
    private final Instant submittedAt;
}
