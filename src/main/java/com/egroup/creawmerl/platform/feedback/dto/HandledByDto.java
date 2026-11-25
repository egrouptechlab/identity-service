package com.egroup.creawmerl.platform.feedback.dto;

/** A staff member on a follow-up: who it is assigned to, or who last handled it. */
public record HandledByDto(int userId, String name) {
}
