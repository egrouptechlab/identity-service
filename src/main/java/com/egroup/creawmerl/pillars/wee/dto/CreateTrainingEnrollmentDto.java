package com.egroup.creawmerl.pillars.wee.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/** Portal request to place a live WEE enrolment into skills training. */
@Data
public class CreateTrainingEnrollmentDto {

    @NotNull
    @Positive
    private Integer enrollmentId;

    @NotNull
    @Pattern(regexp = "(?i)\\s*(tvet|apprenticeship|short_course|community_center|life_skills)\\s*",
            message = "Choose a supported training pathway.")
    private String pathway;

    @Positive
    private Integer partnerInstitutionId;

    @Positive
    private Integer trainerProfessionalId;

    @Size(max = 160)
    private String courseName;

    private LocalDate startDate;

    private LocalDate completionDate;

    @NotNull
    @Pattern(regexp = "(?i)\\s*(ongoing|completed|dropped_out)\\s*",
            message = "Choose ongoing, completed or dropped_out.")
    private String trainingStatus;

    @Size(max = 120)
    @Pattern(regexp = "(?i)\\s*(employed|self_employed|further_training|seeking_work|not_seeking_work)?\\s*",
            message = "Choose a valid current work status.")
    private String currentWorkStatus;

    @Size(max = 160)
    private String workstation;
}
