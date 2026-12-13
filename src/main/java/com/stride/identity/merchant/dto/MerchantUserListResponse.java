package com.stride.identity.merchant.dto;

import java.util.List;

/** A merchant's users, and the roles a user may be given. */
public record MerchantUserListResponse(List<MerchantUserResponse> items, List<RoleOptionResponse> roles) {
}
