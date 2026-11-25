package com.egroup.creawmerl.reporting.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SubmitNarrativeReportDto {

    @NotNull
    private LocalDate submittedDate;

    @NotNull
    @Pattern(regexp = "submitted")
    private String reportStatus;
}
