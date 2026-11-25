package com.egroup.creawmerl.pillars.vawg.dto;

/** An assessment recorded from the app, and whether this request created it ({@code false} on a {@code clientId} replay). */
public record RiskAssessmentResultDto(RiskAssessmentResponseDto assessment, boolean created) {
}
