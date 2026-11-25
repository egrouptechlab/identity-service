package com.egroup.creawmerl.platform.feedback.mapper;

import com.egroup.creawmerl.platform.feedback.dto.FeedbackNamesDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackResponseDto;
import com.egroup.creawmerl.platform.feedback.dto.FollowUpResponseDto;
import com.egroup.creawmerl.platform.feedback.dto.HandledByDto;
import com.egroup.creawmerl.platform.feedback.model.Feedback;
import com.egroup.creawmerl.platform.feedback.model.FeedbackFollowUp;
import com.egroup.creawmerl.shared.util.Masking;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Feedback rows to the DTOs the portal reads. The call-back number leaves here only masked. */
@Component
public class FeedbackMapper {

    public FeedbackResponseDto toResponseDto(final Feedback feedback, final FeedbackFollowUp followUp, final FeedbackNamesDto names) {
        return FeedbackResponseDto.builder()
                .id(feedback.getId())
                .createdAt(feedback.getCreatedAt())
                .updatedAt(feedback.getUpdatedAt())
                .status(feedback.getStatus())
                .reference(feedback.getReference())
                .type(feedback.getFeedbackType())
                .channel(feedback.getSourceChannel())
                .sourceMode(feedback.getSourceMode())
                .identifiedBy(feedback.getIdentifiedBy())
                .participantId(feedback.getParticipantId())
                .participantName(nameOf(names.participantNames(), feedback.getParticipantId()))
                .pillarId(feedback.getPillarId())
                .pillarName(nameOf(names.pillarNames(), feedback.getPillarId()))
                .enrollmentId(feedback.getEnrollmentId())
                .programmeGroupId(feedback.getProgrammeGroupId())
                .subjectType(feedback.getSubjectType())
                .subjectId(feedback.getSubjectId())
                .partnerInstitutionId(feedback.getPartnerInstitutionId())
                .partnerInstitutionName(nameOf(names.institutionNames(), feedback.getPartnerInstitutionId()))
                .countyId(feedback.getCountyId())
                .countyName(nameOf(names.countyNames(), feedback.getCountyId()))
                .rating(feedback.getRating())
                .categoryCode(feedback.getCategoryCode())
                .answers(feedback.getAnswers())
                .comment(feedback.getComment())
                .language(feedback.getLanguage())
                .submittedAt(feedback.getSubmittedAt())
                .hasCallback(feedback.getCallbackPhone() != null)
                .maskedCallbackPhone(Masking.maskPhone(feedback.getCallbackPhone()))
                .callbackTime(feedback.getCallbackTime())
                .followUp(followUp == null ? null : toFollowUpDto(followUp, names.userNames()))
                .build();
    }

    private static FollowUpResponseDto toFollowUpDto(final FeedbackFollowUp followUp, final Map<Integer, String> userNames) {
        return new FollowUpResponseDto(followUp.getFollowUpStatus(), handledBy(followUp.getAssignedTo(), userNames), followUp.getNotes(),
                handledBy(followUp.getLastHandledBy(), userNames), followUp.getLastHandledAt(), followUp.getResolvedAt());
    }

    private static HandledByDto handledBy(final Integer userId, final Map<Integer, String> userNames) {
        return userId == null ? null : new HandledByDto(userId, userNames.get(userId));
    }

    private static String nameOf(final Map<Integer, String> names, final Integer id) {
        return id == null ? null : names.get(id);
    }
}
