package com.egroup.creawmerl.platform.usermanagement.dto;

/** A staff member as other modules may show them to pick: a name and a job title, never contact details. */
public record StaffMemberDto(Integer id, String name, String title) {
}
