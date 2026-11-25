package com.egroup.creawmerl.platform.usermanagement.dto;

/**
 * An effective permission and the pillar it is held for; {@code pillarId} is {@code null} for all pillars.
 */
public record GrantResponseDto(String permissionCode, Integer pillarId) {
}
