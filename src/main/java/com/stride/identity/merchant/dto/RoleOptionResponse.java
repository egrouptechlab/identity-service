package com.stride.identity.merchant.dto;


/** A role the portal offers when giving a merchant user or API client access. */
public record RoleOptionResponse(String code, String name, String description) {
}
