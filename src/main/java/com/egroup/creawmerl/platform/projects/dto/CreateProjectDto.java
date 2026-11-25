package com.egroup.creawmerl.platform.projects.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CreateProjectDto {

    @NotNull
    @Positive
    private Integer pillarId;

    @NotBlank
    @Size(max = 200)
    private String name;

    @Positive
    private Integer donorId;

    private LocalDate startDate;
    private LocalDate endDate;
    private String notes;
}
