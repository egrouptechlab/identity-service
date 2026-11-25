package com.egroup.creawmerl.pillars.wee.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Skills-training pathway, institution and course captured by the field app. */
@Data
public class TrainingPlacementAnswersDto {
    @NotBlank
    @Pattern(regexp = "(?i)\\s*(tvet|apprenticeship|short_course|community_center|life_skills)\\s*",
            message = "Choose a supported training pathway.")
    private String pathway;

    @Size(max = 160)
    private String institution;

    @NotBlank
    @Size(max = 160)
    private String course;
}
