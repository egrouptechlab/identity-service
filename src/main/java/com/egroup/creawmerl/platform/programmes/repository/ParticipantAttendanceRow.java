package com.egroup.creawmerl.platform.programmes.repository;

import java.time.LocalDate;

/** A participant's attendance in a pillar: the distinct planned topics attended and the latest session attended. */
public record ParticipantAttendanceRow(int participantId, long plannedTopics, LocalDate lastAttended) {
}
