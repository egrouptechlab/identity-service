package com.egroup.creawmerl.platform.usermanagement.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

/** A {@code user_role} assignment in its API shape, with the user, role and pillar names for display. */
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class UserRoleResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    private final String statusDescription;

    @JsonProperty("is_deleted")
    private final boolean deleted;

    private final Integer userId;

    private final Integer roleId;

    private final Integer pillarId;

    private final String userName;

    private final String roleName;

    private final String pillarName;
}
