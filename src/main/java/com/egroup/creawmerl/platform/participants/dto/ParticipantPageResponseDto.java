package com.egroup.creawmerl.platform.participants.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;

/**
 * A page of the participant registry, with the facet counts the registry's metric cards read (portal
 * contract, Paged lists). {@code facets} is left out unless the request asked for some.
 */
@Getter
@Builder
public class ParticipantPageResponseDto {

    private final List<ParticipantResponseDto> items;
    private final int page;
    private final int pageSize;
    private final long totalItems;
    private final int totalPages;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final Map<String, Map<String, Long>> facets;
}
