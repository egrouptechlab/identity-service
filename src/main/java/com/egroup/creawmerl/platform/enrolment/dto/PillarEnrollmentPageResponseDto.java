package com.egroup.creawmerl.platform.enrolment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;

/** A page of the pillar enrolment register, with the {@code enrollmentStatus}/{@code currentStageCode} counts when {@code facet} asked for one. */
@Getter
@Builder
public class PillarEnrollmentPageResponseDto {

    private final List<PillarEnrollmentResponseDto> items;
    private final int page;
    private final int pageSize;
    private final long totalItems;
    private final int totalPages;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final Map<String, Map<String, Long>> facets;
}
