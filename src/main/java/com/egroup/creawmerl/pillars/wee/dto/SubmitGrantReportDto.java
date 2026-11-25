package com.egroup.creawmerl.pillars.wee.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SubmitGrantReportDto {
    @NotNull
    private LocalDate submittedDate;

    @NotNull
    @Positive
    private Integer documentId;
}
