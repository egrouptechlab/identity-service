package com.egroup.creawmerl.pillars.vawg.dto;

/** A sitting logged from the app, and whether this request created it ({@code false} on a {@code clientId} replay). */
public record MediationSessionResultDto(MediationSessionResponseDto session, boolean created) {
}
