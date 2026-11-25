package com.egroup.creawmerl.platform.usermanagement.dto;

/**
 * One row of the grant query: a permission code, the assignment's pillar ({@code null} for all), and
 * the ids of the role and grant link that produced it so
 * admin safeguards can ask what a user would hold without that role or grant.
 */
public record GrantRow(String permissionCode, Integer pillarId, Integer roleId, Integer rolePermissionId) {
}
