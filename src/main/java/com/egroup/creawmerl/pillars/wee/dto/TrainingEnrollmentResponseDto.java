package com.egroup.creawmerl.pillars.wee.dto;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.time.LocalDate;

/** Portal representation of one WEE skills-training placement. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class TrainingEnrollmentResponseDto {

    private final int id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    private final String statusDescription;

    private final int enrollmentId;

    private final String pathway;

    private final Integer partnerInstitutionId;

    private final Integer trainerProfessionalId;

    private final String courseName;

    private final LocalDate startDate;

    private final LocalDate completionDate;

    private final String trainingStatus;

    private final String currentWorkStatus;

    private final String workstation;

    private final String institutionName;
}
