package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import com.egroup.creawmerl.platform.feedback.model.FeedbackType;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.platform.feedback.model.SourceMode;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.Map;

/**
 * One finished feedback flow, as a channel hands it to {@code FeedbackService.submit}, with the caller and
 * the subject already resolved (the channel API does that). No {@code toString}: it carries a phone
 * number and free text.
 */
@Getter
@Builder
public class FeedbackSubmissionDto {

    private final String sourceRef;
    private final String reference;
    private final FeedbackType type;
    private final FeedbackChannel channel;
    private final SourceMode sourceMode;
    private final IdentifiedBy identifiedBy;
    private final Integer participantId;
    private final Integer pillarId;
    private final Integer enrollmentId;
    private final Integer programmeGroupId;
    private final FeedbackSubject subjectType;
    private final Integer subjectId;
    private final Integer partnerInstitutionId;
    private final Integer countyId;
    private final Integer rating;
    private final String categoryCode;
    private final Map<String, String> answers;
    private final String comment;
    /** The caller said it is safe to call {@link #callbackPhone}; without it the number is not kept. */
    private final boolean safeToCall;
    private final String callbackPhone;
    private final String callbackTime;
    private final String language;
    private final Instant submittedAt;
}
