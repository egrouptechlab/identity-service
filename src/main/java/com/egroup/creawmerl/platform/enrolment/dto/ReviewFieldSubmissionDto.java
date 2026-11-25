package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotNull;

/** The portal's review of a field submission ({@code PATCH /field-submissions/:id}): {@code VERIFIED} or {@code DISPUTED}. */
public record ReviewFieldSubmissionDto(@NotNull(message = UserMessages.REQUIRED) StageEventStatus stageEventStatus) {
}
