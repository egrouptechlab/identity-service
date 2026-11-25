package com.egroup.creawmerl.reporting.dto;

import java.beans.ConstructorProperties;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReportCalendarFiltersDto extends FiltersDto {

    @Positive
    private Integer pillarId;

    @Positive
    private Integer ownerId;

    private String facet;

    @ConstructorProperties({"page", "pageSize", "pillarId", "ownerId", "status", "search", "facet"})
    public ReportCalendarFiltersDto(
            final Integer page,
            final Integer pageSize,
            final Integer pillarId,
            final Integer ownerId,
            final String status,
            final String search,
            final String facet) {
        super(page, pageSize, search, status);
        this.pillarId = pillarId;
        this.ownerId = ownerId;
        this.facet = facet;
    }

}
