package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/** A merchant's users, and the roles a user may be given. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MerchantUserListResponse(List<MerchantUserResponse> items, List<RoleOptionResponse> roles) {
}
