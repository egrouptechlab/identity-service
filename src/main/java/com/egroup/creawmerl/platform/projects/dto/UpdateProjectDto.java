package com.egroup.creawmerl.platform.projects.dto;

import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.Pattern;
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
public class UpdateProjectDto {

    @Positive
    private Integer pillarId;

    @Pattern(regexp = ValidationPatterns.NOT_BLANK)
    @Size(max = 200)
    private String name;

    @Positive
    private Integer donorId;

    private LocalDate startDate;
    private LocalDate endDate;
    private String notes;

    @Pattern(regexp = "ACTIVE|INACTIVE")
    private String status;

    private String statusDescription;
}
