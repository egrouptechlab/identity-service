package com.egroup.creawmerl.pillars.wee.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/** Weekly attendance and practical assessment captured by the field app. */
@Data
public class TrainingAttendanceAnswersDto {
    @NotBlank
    @Pattern(regexp = "(?i)\\s*week\\s+[1-9][0-9]*\\s*",
            message = "Use a week label such as Week 7.")
    private String week;

    @NotBlank
    @Pattern(regexp = "(?i)\\s*(DAYS_0_2|DAYS_3_4|DAYS_5)\\s*",
            message = "Choose a valid attendance-days value.")
    private String daysAttended;

    @Pattern(regexp = "(?i)\\s*(NOT_YET|COMPETENT|DISTINCTION)?\\s*",
            message = "Choose a valid practical-assessment value.")
    private String practicalAssessment;

    private String trainerNotes;
}
