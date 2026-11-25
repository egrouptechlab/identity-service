package com.egroup.creawmerl.platform.people.dto;

import com.egroup.creawmerl.platform.people.model.PersonKind;

/** One person a record can be assigned to: who they are ({@code kind}, {@code id}), their name and a short description, never contact details. */
public record AssigneeResponseDto(PersonKind kind, Integer id, String name, String detail) {
}
