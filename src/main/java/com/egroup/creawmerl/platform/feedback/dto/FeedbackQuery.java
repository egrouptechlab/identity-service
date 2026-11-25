package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackType;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;

import java.time.Instant;
import java.util.Collection;

/**
 * The resolved filters of a feedback list, as the repository reads them: the caller's pillars
 * ({@code allPillars}, else {@code pillarIds}, plus rows with no pillar), and each filter or {@code null}.
 * {@code from} is included and {@code to} excluded.
 */
public record FeedbackQuery(boolean allPillars, Collection<Integer> pillarIds, FeedbackType type, FeedbackChannel channel,
                            Integer pillarId, String followUpStatus, Integer assignedTo, Integer partnerInstitutionId,
                            Integer countyId, IdentifiedBy identifiedBy, Instant from, Instant to, String reference) {
}
