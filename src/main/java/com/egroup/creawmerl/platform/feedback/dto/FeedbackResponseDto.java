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
 * A piece of feedback as the portal reads it: the row with the names of what it links to. The call-back
 * number is only ever masked here; {@code participantName} is {@code null} for a caller who can't read
 * that participant.
 */
@Getter
@Builder
public class FeedbackResponseDto {

    private final int id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final String reference;
    private final FeedbackType type;
    private final FeedbackChannel channel;
    private final SourceMode sourceMode;
    private final IdentifiedBy identifiedBy;
    private final Integer participantId;
    private final String participantName;
    private final Integer pillarId;
    private final String pillarName;
    private final Integer enrollmentId;
    private final Integer programmeGroupId;
    private final FeedbackSubject subjectType;
    private final Integer subjectId;
    private final Integer partnerInstitutionId;
    private final String partnerInstitutionName;
    private final Integer countyId;
    private final String countyName;
    private final Integer rating;
    private final String categoryCode;
    private final Map<String, String> answers;
    private final String comment;
    private final String language;
    private final Instant submittedAt;
    private final boolean hasCallback;
    private final String maskedCallbackPhone;
    private final String callbackTime;
    private final FollowUpResponseDto followUp;
}
