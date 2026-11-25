package com.egroup.creawmerl.pillars.wee.dto;

import java.time.LocalDate;

/** A skills training placement, for rating over the channels: the course (or host) name, start and status only. */
public record RecentTrainingDto(Integer id, Integer enrollmentId, String courseName, LocalDate startDate, String trainingStatus) {
}
