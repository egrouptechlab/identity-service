package com.egroup.creawmerl.platform.feedback.dto;

import java.time.LocalDate;

/**
 * Something the caller can rate: a session, a training or a VAWG service ({@code kind} is the
 * {@code FeedbackSubject}), with its neutral label code for the menu and its descriptive fields. Never notes,
 * outcomes or anyone else's name.
 */
public record ChannelSessionItemDto(String ref, String kind, String pillarCode, String labelCode, LocalDate date, String status,
                                    String serviceType, String groupName, String activityTypeName, String topicName, String courseName,
                                    String venue) {
}
