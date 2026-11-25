package com.egroup.creawmerl.reporting.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReportCalendarPageDto {

    private List<ReportCalendarRowDto> items;
    private int page;
    private int pageSize;
    private long totalItems;
    private int totalPages;
    private Map<String, Map<String, Long>> facets;
}
