package com.egroup.creawmerl.platform.programmes.dto;

import java.time.LocalDate;

/**
 * A session a participant attended, for rating over the channels: its group, activity type, topic and venue.
 * Never notes, summaries or facilitators.
 */
public record AttendedSessionDto(Integer id, Integer pillarId, Integer enrollmentId, LocalDate date, String status, Integer groupId,
                                 String groupName, String groupTypeCode, String activityTypeName, String topicName, String venue) {
}
