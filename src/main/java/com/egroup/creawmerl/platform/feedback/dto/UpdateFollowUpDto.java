package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FollowUpStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Size;

/**
 * A change to a follow-up ({@code PATCH /feedback/{id}/follow-up}): a forward {@code status}, taking it
 * ({@code assignToMe: true}) or letting it go ({@code false}), and {@code notes}, which replace the old ones.
 */
public record UpdateFollowUpDto(
        FollowUpStatus status,
        Boolean assignToMe,
        @Size(max = 2000, message = UserMessages.AT_MOST_MAX_CHARACTERS)
        String notes) {
}
