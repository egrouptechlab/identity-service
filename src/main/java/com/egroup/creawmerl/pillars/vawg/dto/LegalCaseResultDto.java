package com.egroup.creawmerl.pillars.vawg.dto;

/** A case opened from the app, and whether this request created it ({@code false} on a {@code clientId} replay). */
public record LegalCaseResultDto(LegalCaseResponseDto legalCase, boolean created) {
}
