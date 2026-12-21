package com.stride.identity.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Body of {@code POST /users/{id}/roles}: one global role to assign. */
@Value
@Builder
@Jacksonized
public class UserRoleRequest {
    @NotBlank
    String roleCode;
}
