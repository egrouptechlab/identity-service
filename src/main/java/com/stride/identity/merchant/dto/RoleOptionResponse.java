package com.stride.identity.merchant.dto;

import com.stride.identity.platform.accesscontrol.Role;

/** A role the portal offers when giving a merchant user or API client access. */
public record RoleOptionResponse(String code, String name, String description) {

    public static RoleOptionResponse of(final Role role) {
        return new RoleOptionResponse(role.getCode(), role.getName(), role.getDescription());
    }
}
