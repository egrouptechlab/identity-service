package com.egroup.creawmerl.platform.participants.dto;

/** The outcome of a field registration: the participant, and whether this request created them (201) or replayed an earlier one (200). */
public record FieldRegistrationDto(FieldParticipantResponseDto participant, boolean created) {
}
