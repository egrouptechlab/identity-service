package com.egroup.creawmerl.pillars.wee.dto;

import java.util.List;

/** {@code GET /grants/:id?signoffs=true}: who took each step, and every step in order from the audit log. */
public record GrantSignoffsResponseDto(String preparedBy, String reviewedBy, String approvedBy, List<GrantSignoffEventDto> history) {
}
