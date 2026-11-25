package com.egroup.creawmerl.reporting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CreateNarrativeReportDto {

    @NotNull
    @Positive
    private Integer projectId;

    @NotBlank
    private String notes;

    @NotNull
    private LocalDate reportingPeriodStart;

    @NotNull
    private LocalDate reportingPeriodEnd;

    @NotBlank
    @Pattern(regexp = "pending")
    private String reportStatus;
}
