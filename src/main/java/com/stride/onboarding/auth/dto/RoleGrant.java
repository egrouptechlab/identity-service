package com.stride.onboarding.auth.dto;

/**
 * One role held by the session's principal, as reported in {@code X-User-Grants}.
 * {@code organisationId} is null for a platform role, or the merchant id for a scoped role.
 */
public record RoleGrant(String role, Long organisationId) {
}
