package com.stride.identity.merchant.dto;

import java.util.List;

/** A merchant's API clients, and the roles a client may be given. */
public record ApiClientListResponse(List<ApiClientResponse> items, List<RoleOptionResponse> roles) {
}
