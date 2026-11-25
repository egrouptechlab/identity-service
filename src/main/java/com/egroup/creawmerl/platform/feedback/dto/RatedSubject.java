package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;

/** A subject a participant has a live rating for. */
public record RatedSubject(FeedbackSubject subjectType, Integer subjectId) {
}
