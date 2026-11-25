package com.egroup.creawmerl.platform.enrolment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.util.List;

/** Shared enrolment intake details; violence types and service paths apply only to VAWG. */
@Getter
@Builder
@EqualsAndHashCode
@Jacksonized
public class EnrollmentAnswersDto {

    @Pattern(regexp = "SELF|POLICE|HEALTH_FACILITY|COMMUNITY", message = "Choose a supported referral source.")
    private final String referralSource;

    private final List<@NotNull @Pattern(regexp = "PHYSICAL|SEXUAL|EMOTIONAL|ECONOMIC|FGM",
            message = "Choose a supported violence type.") String> violenceTypes;

    private final List<@NotNull @Pattern(regexp = "COUNSELLING|LEGAL|MEDIATION",
            message = "Choose COUNSELLING, LEGAL or MEDIATION.") String> servicePaths;
}
