package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** A role the portal offers when giving a merchant user or API client access. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RoleOptionResponse(String code, String name, String description) {
}
