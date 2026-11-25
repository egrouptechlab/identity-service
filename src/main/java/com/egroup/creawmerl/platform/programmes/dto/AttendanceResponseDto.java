package com.egroup.creawmerl.platform.programmes.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class AttendanceResponseDto {
    private final Integer id;
    private final Integer sessionId;
    private final Integer participantId;
    private final Integer groupMemberId;
    private final String attendeeName;
    @JsonProperty("is_deleted") private final boolean deleted;
}
