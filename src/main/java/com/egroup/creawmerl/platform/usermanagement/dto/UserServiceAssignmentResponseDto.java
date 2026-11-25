package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class UserServiceAssignmentResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    private final String statusDescription;

    @JsonProperty("is_deleted")
    private final boolean deleted;

    private final Integer userId;

    private final Integer pillarId;

    private final StaffServiceCode serviceCode;

    private final String userName;

    private final String pillarName;
}
