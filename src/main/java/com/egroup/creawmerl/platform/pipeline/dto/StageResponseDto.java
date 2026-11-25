package com.egroup.creawmerl.platform.pipeline.dto;

import lombok.Builder;

/** A stage as clients pick and show it: {@code optional} is {@code is_optional}. */
@Builder
public record StageResponseDto(Integer id, String code, String name, int stepNo, boolean optional) {
}
