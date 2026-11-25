package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;

import java.time.LocalDate;
import java.util.List;

/**
 * Feedback figures for a date range, over the rows the caller may read. Ratings are grouped by pillar
 * and what was rated; activity sessions also by activity type ({@code activityTypeId} is {@code null} otherwise).
 */
public record FeedbackSummaryDto(LocalDate from, LocalDate to, List<SessionRating> sessionRatings,
                                 List<ProgrammeSatisfaction> programmeSatisfaction, List<Problem> problems,
                                 FollowUps followUps, List<ChannelCount> byChannel) {

    public record SessionRating(Integer pillarId, FeedbackSubject subjectType, Integer activityTypeId, String activityTypeName, double average, long count) {
    }

    /** {@code satisfiedShare}: programme-feedback ratings of 1–2 over all of them. */
    public record ProgrammeSatisfaction(Integer pillarId, double satisfiedShare, long count) {
    }

    public record Problem(String categoryCode, Integer partnerInstitutionId, long count) {
    }

    /** Open follow-ups now, the oldest one's age in days, and the average days from submission to resolution. */
    public record FollowUps(long open, Long oldestOpenDays, Double averageDaysToResolve) {
    }

    public record ChannelCount(FeedbackChannel channel, long count) {
    }
}
