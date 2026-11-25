package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FollowUpStatus;

import java.time.Instant;

/** A follow-up as the portal reads it. */
public record FollowUpResponseDto(FollowUpStatus status, HandledByDto assignedTo, String notes, HandledByDto lastHandledBy,
                                  Instant lastHandledAt, Instant resolvedAt) {
}
