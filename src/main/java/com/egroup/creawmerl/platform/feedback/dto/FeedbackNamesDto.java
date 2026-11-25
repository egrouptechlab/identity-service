package com.egroup.creawmerl.platform.feedback.dto;

import java.util.Map;

/**
 * Every name a page of feedback shows, looked up once. {@code participantNames} holds only the
 * participants the caller may read.
 */
public record FeedbackNamesDto(Map<Integer, String> participantNames, Map<Integer, String> pillarNames,
                               Map<Integer, String> institutionNames, Map<Integer, String> countyNames,
                               Map<Integer, String> userNames) {
}
