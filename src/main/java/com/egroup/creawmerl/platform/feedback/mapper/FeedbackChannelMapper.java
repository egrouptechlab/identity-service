package com.egroup.creawmerl.platform.feedback.mapper;

import com.egroup.creawmerl.pillars.vawg.dto.VawgServiceItemDto;
import com.egroup.creawmerl.pillars.wee.dto.RecentTrainingDto;
import com.egroup.creawmerl.platform.feedback.dto.CallerSession;
import com.egroup.creawmerl.platform.feedback.dto.ChannelCountyDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelFeedbackRequestDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelProgrammeItemDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelReceiptDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelRef;
import com.egroup.creawmerl.platform.feedback.dto.ChannelSessionItemDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackReceiptDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackSubmissionDto;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.platform.location.dto.CountyNodeResponseDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.programmes.dto.AttendedSessionDto;
import com.egroup.creawmerl.platform.programmes.dto.ChannelGroupDto;
import org.springframework.stereotype.Component;

/**
 * Maps between the channel API's payloads and the feedback module's own shapes: context items from the owning
 * modules' read DTOs, and a channel submission into {@link FeedbackSubmissionDto} once its caller and refs are
 * resolved. The labels and refs are decided by the services; this only copies fields.
 */
@Component
public class FeedbackChannelMapper {

    private static final String ENROLMENT = "ENROLMENT";
    private static final String GROUP = "GROUP";

    public ChannelProgrammeItemDto toProgrammeItem(final String ref, final ParticipantEnrolmentDto enrolment, final String pillarCode,
                                                   final String pillarName, final String labelCode) {
        return new ChannelProgrammeItemDto(ref, ENROLMENT, pillarCode, labelCode, pillarName, null, null, enrolment.getStatus());
    }

    public ChannelProgrammeItemDto toProgrammeItem(final String ref, final ChannelGroupDto group, final String pillarCode,
                                                   final String labelCode) {
        return new ChannelProgrammeItemDto(ref, GROUP, pillarCode, labelCode, group.name(), group.typeCode(), group.typeName(), group.status());
    }

    public ChannelSessionItemDto toSessionItem(final String ref, final AttendedSessionDto session, final String pillarCode,
                                               final String labelCode) {
        return new ChannelSessionItemDto(ref, "ACTIVITY_SESSION", pillarCode, labelCode, session.date(), session.status(), null,
                session.groupName(), session.activityTypeName(), session.topicName(), null, session.venue());
    }

    public ChannelSessionItemDto toSessionItem(final String ref, final RecentTrainingDto training, final String labelCode) {
        return new ChannelSessionItemDto(ref, "TRAINING_ENROLLMENT", "WEE", labelCode, training.startDate(), training.trainingStatus(), null,
                null, null, null, training.courseName(), null);
    }

    public ChannelSessionItemDto toSessionItem(final String ref, final VawgServiceItemDto service, final String labelCode) {
        return new ChannelSessionItemDto(ref, service.kind().name(), "VAWG", labelCode, service.date(), service.status(),
                service.serviceType(), null, null, null, null, null);
    }

    /**
     * The submission {@code FeedbackService} saves: the caller from the token ({@code caller} {@code null}: anonymous),
     * the subject or programme from the resolved ref, and the call-back number only when it may be kept.
     */
    public FeedbackSubmissionDto toSubmission(final ChannelFeedbackRequestDto request, final CallerSession caller, final ChannelRef ref,
                                              final String callbackPhone) {
        boolean subject = ref != null && ref.kind() == ChannelRef.Kind.SUBJECT;
        return FeedbackSubmissionDto.builder()
                .sourceRef(request.getSourceRef())
                .reference(request.getReference())
                .type(request.getType())
                .channel(request.getChannel())
                .sourceMode(request.getSourceMode())
                .identifiedBy(caller == null ? IdentifiedBy.NONE : caller.identifiedBy())
                .participantId(caller == null ? null : caller.participantId())
                .pillarId(ref == null ? null : ref.pillarId())
                .enrollmentId(ref == null ? null : ref.enrollmentId())
                .programmeGroupId(ref == null ? null : ref.programmeGroupId())
                .subjectType(subject ? ref.subjectType() : null)
                .subjectId(subject ? ref.id() : null)
                .partnerInstitutionId(request.getPartnerInstitutionId())
                .countyId(request.getCountyId())
                .rating(request.getRating())
                .categoryCode(request.getCategoryCode())
                .answers(request.getAnswers())
                .comment(request.getComment())
                .safeToCall(callbackPhone != null)
                .callbackPhone(callbackPhone)
                .callbackTime(callbackPhone == null ? null : request.getCallbackTime())
                .language(request.getLanguage())
                .submittedAt(request.getSubmittedAt())
                .build();
    }

    public ChannelCountyDto toCounty(final CountyNodeResponseDto county) {
        return new ChannelCountyDto(county.id(), county.name());
    }

    public ChannelReceiptDto toReceipt(final FeedbackReceiptDto receipt) {
        return new ChannelReceiptDto(receipt.reference(), receipt.replay());
    }
}
