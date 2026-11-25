package com.egroup.creawmerl.platform.usermanagement.dto;

/** An active role on an active assignment, with the assignment's pillar ({@code null} = all). */
public record RoleAssignmentRow(String roleName, Integer pillarId) {
}
