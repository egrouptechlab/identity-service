package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

@Getter
@Setter
public class SessionFiltersDto extends FiltersDto {
    @Positive private Integer activityTypeId;
    @Positive private Integer groupId;
    @Positive private Integer enrollmentId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;
    @AssertTrue(message = "The end date must not precede the start date.")
    @JsonIgnore
    public boolean isDateRangeValid() {
        return from == null || to == null || !to.isBefore(from);
    }
}
