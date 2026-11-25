package com.egroup.creawmerl.platform.feedback.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;

/** A page of feedback, with the {@code followUpStatus} counts when the request asked for them. */
@Getter
@Builder
public class FeedbackPageResponseDto {

    private final List<FeedbackResponseDto> items;
    private final int page;
    private final int pageSize;
    private final long totalItems;
    private final int totalPages;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final Map<String, Map<String, Long>> facets;
}
