package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.dto.CallerSession;
import com.egroup.creawmerl.platform.feedback.dto.ChannelFeedbackRequestDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelReceiptDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelRef;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackReceiptDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackSubmissionDto;
import com.egroup.creawmerl.platform.feedback.mapper.FeedbackChannelMapper;
import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import com.egroup.creawmerl.platform.feedback.model.FeedbackType;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ChannelSubmissionService: saving a finished flow from the channels service")
class ChannelSubmissionServiceTest {

    private static final String TOKEN = "ct_9f2abc";
    private static final int PARTICIPANT = 7;
    private static final ChannelRef COUNSELLING = ChannelRef.subject(FeedbackSubject.COUNSELLING_SESSION, 301, 1, 41, null);
    private static final ChannelRef GROUP = ChannelRef.group(31, 3);

    @Mock
    private RedisUtil redis;
    @Mock
    private FeedbackService feedbackService;

    private ChannelSubmissionService service;

    @BeforeEach
    void setUp() {
        service = new ChannelSubmissionService(new CallerTokenService(redis, ChannelTestData.PROPERTIES), feedbackService,
                new FeedbackChannelMapper());
        when(redis.get(RedisKeys.channelCaller(Hashing.hashSha256(TOKEN))))
                .thenReturn(JsonUtils.toJson(new CallerSession(PARTICIPANT, IdentifiedBy.ID_NUMBER, Map.of("rC0uns", COUNSELLING, "rGr0up", GROUP))));
        when(feedbackService.submit(any(), anyString())).thenReturn(new FeedbackReceiptDto(91, "K7Q2MX", false));
        when(feedbackService.findSaved(anyString())).thenReturn(Optional.empty());
    }

    private static ChannelFeedbackRequestDto sessionRating(final String subjectRef) {
        ChannelFeedbackRequestDto request = new ChannelFeedbackRequestDto();
        request.setCallerToken(TOKEN);
        request.setChannel(FeedbackChannel.USSD);
        request.setSourceRef("ussd:5b1c:SESSION_RATING");
        request.setReference("K7Q2MX");
        request.setType(FeedbackType.SESSION_RATING);
        request.setSubjectRef(subjectRef);
        request.setRating(4);
        request.setPhone("+254712345678");
        request.setLanguage("en");
        request.setSubmittedAt(Instant.parse("2026-11-07T08:13:40Z"));
        return request;
    }

    private FeedbackSubmissionDto submitted(final String operation) {
        ArgumentCaptor<FeedbackSubmissionDto> submission = ArgumentCaptor.forClass(FeedbackSubmissionDto.class);
        verify(feedbackService).submit(submission.capture(), eq(operation));
        return submission.getValue();
    }

    @Test
    @DisplayName("the participant and how they were identified come from the token, and the ref resolves to its subject and pillar")
    void fromToken() {
        ChannelReceiptDto receipt = service.submit(sessionRating("rC0uns"));

        assertThat(receipt).isEqualTo(new ChannelReceiptDto("K7Q2MX", false));
        FeedbackSubmissionDto submission = submitted("ussd/session-rating");
        assertThat(submission.getParticipantId()).isEqualTo(PARTICIPANT);
        assertThat(submission.getIdentifiedBy()).isEqualTo(IdentifiedBy.ID_NUMBER);
        assertThat(submission.getSubjectType()).isEqualTo(FeedbackSubject.COUNSELLING_SESSION);
        assertThat(submission.getSubjectId()).isEqualTo(301);
        assertThat(submission.getPillarId()).isEqualTo(1);
        assertThat(submission.getEnrollmentId()).isEqualTo(41);
    }

    @Test
    @DisplayName("a ref that isn't in this caller's context, such as another caller's, is 422 and nothing is saved")
    void foreignRef() {
        assertThatThrownBy(() -> service.submit(sessionRating("rSomeoneElses"))).isInstanceOfSatisfying(ValidationException.class,
                e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("subjectRef"));
        verify(feedbackService, never()).submit(any(), anyString());
    }

    @Test
    @DisplayName("an expired caller token is 422 on callerToken, so the retry queue stops retrying it")
    void expiredToken() {
        ChannelFeedbackRequestDto request = sessionRating("rC0uns");
        request.setCallerToken("ct_expired");

        assertThatThrownBy(() -> service.submit(request)).isInstanceOfSatisfying(ValidationException.class,
                e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("callerToken"));
    }

    @Test
    @DisplayName("a retry of a flow already saved answers replay even after its caller token expired")
    void replayAfterTokenExpired() {
        ChannelFeedbackRequestDto retry = sessionRating("rC0uns");
        retry.setCallerToken("ct_expired");
        when(feedbackService.findSaved("ussd:5b1c:SESSION_RATING")).thenReturn(Optional.of(new FeedbackReceiptDto(91, "K7Q2MX", true)));

        assertThat(service.submit(retry)).isEqualTo(new ChannelReceiptDto("K7Q2MX", true));
        verify(feedbackService, never()).submit(any(), anyString());
    }

    @Test
    @DisplayName("programme feedback resolves its programme ref to the group and pillar")
    void programmeRef() {
        ChannelFeedbackRequestDto request = sessionRating(null);
        request.setType(FeedbackType.PROGRAMME_FEEDBACK);
        request.setSourceRef("ussd:5b1c:PROGRAMME_FEEDBACK");
        request.setProgrammeRef("rGr0up");

        service.submit(request);

        FeedbackSubmissionDto submission = submitted("ussd/programme-feedback");
        assertThat(submission.getProgrammeGroupId()).isEqualTo(31);
        assertThat(submission.getPillarId()).isEqualTo(3);
        assertThat(submission.getSubjectType()).isNull();
    }

    @Test
    @DisplayName("with no token the caller is anonymous, with no participant")
    void anonymous() {
        ChannelFeedbackRequestDto request = sessionRating(null);
        request.setCallerToken(null);
        request.setType(FeedbackType.ACCESS_CHALLENGE);
        request.setSourceRef("ussd:9d2e:ACCESS_CHALLENGE");
        request.setCategoryCode("WAITED_TOO_LONG");
        request.setRating(null);

        service.submit(request);

        FeedbackSubmissionDto submission = submitted("ussd/access-challenge");
        assertThat(submission.getIdentifiedBy()).isEqualTo(IdentifiedBy.NONE);
        assertThat(submission.getParticipantId()).isNull();
    }

    @Test
    @DisplayName("the calling phone becomes the call-back number only when it is safe to call and the type is followed up")
    void callbackOnlyWhenSafe() {
        ChannelFeedbackRequestDto unsafe = sessionRating(null);
        unsafe.setType(FeedbackType.FOLLOW_UP_REQUEST);
        unsafe.setSourceRef("ussd:1:FOLLOW_UP_REQUEST");
        unsafe.setCategoryCode("NEED_HELP");
        unsafe.setRating(null);
        unsafe.setSafeToCall(false);
        service.submit(unsafe);
        assertThat(submitted("ussd/follow-up-request").getCallbackPhone()).isNull();

        ChannelFeedbackRequestDto rating = sessionRating("rC0uns");
        rating.setSafeToCall(true);
        service.submit(rating);
        assertThat(submitted("ussd/session-rating").getCallbackPhone()).isNull();
    }

    @Test
    @DisplayName("a safe-to-call request passes the calling phone on as the call-back number")
    void callbackWhenSafe() {
        ChannelFeedbackRequestDto request = sessionRating(null);
        request.setType(FeedbackType.FOLLOW_UP_REQUEST);
        request.setSourceRef("ussd:2:FOLLOW_UP_REQUEST");
        request.setCategoryCode("NEED_HELP");
        request.setRating(null);
        request.setSafeToCall(true);
        request.setCallbackTime("MORNING");

        service.submit(request);

        FeedbackSubmissionDto submission = submitted("ussd/follow-up-request");
        assertThat(submission.getCallbackPhone()).isEqualTo("+254712345678");
        assertThat(submission.isSafeToCall()).isTrue();
        assertThat(submission.getCallbackTime()).isEqualTo("MORNING");
    }
}
