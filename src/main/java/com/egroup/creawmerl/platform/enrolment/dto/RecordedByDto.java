package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;

/** The staff member who recorded or approved something: their user id and full name. */
public record RecordedByDto(Integer userId, String name) {

    /** Who made a row, from its CREATE audit entry; {@code null} when the row has none (seeded data). */
    public static RecordedByDto from(final AuditLogResponseDto creationLog) {
        return creationLog == null ? null : new RecordedByDto(creationLog.getPerformedBy(), creationLog.getPerformedByName());
    }
}
