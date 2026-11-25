package com.egroup.creawmerl.platform.pillar.dto;

import com.egroup.creawmerl.platform.pillar.model.StageDisplay;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

/** A {@code pillar} row; {@code lead_user_name} is derived. */
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class PillarResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    private final String statusDescription;

    @JsonProperty("is_deleted")
    private final boolean deleted;

    private final String code;

    private final String name;

    private final String focusDescription;

    private final Integer leadUserId;

    private final String leadUserName;

    private final StageDisplay stageDisplay;

    private final String servicePathList;
}
