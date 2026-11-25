package com.egroup.creawmerl.pillars.vawg.dto;

/** A session logged from the app, and whether this request created it ({@code false} on a {@code clientId} replay). */
public record CounsellingSessionResultDto(CounsellingSessionResponseDto session, boolean created) {
}
