package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.feedback.config.FeedbackProperties;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackReceiptDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackSubmissionDto;
import com.egroup.creawmerl.platform.feedback.model.Feedback;
import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackFollowUp;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import com.egroup.creawmerl.platform.feedback.model.FeedbackType;
import com.egroup.creawmerl.platform.feedback.model.FollowUpStatus;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackFollowUpRepository;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackRepository;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FeedbackService: saving feedback from any channel")
class FeedbackServiceTest {

    private static final int VAWG = 1;
    private static final int WEE = 2;
    private static final int SRHR = 3;
    private static final int PARTICIPANT = 7;
    private static final int SESSION = 81;
    private static final int CLINIC = 12;
    private static final Instant NOW = Instant.parse("2026-11-07T08:13:40Z");
    private static final String OPERATION = "ussd/session-rating";

    @Mock
    private FeedbackRepository feedbackRepository;
    @Mock
    private FeedbackFollowUpRepository followUpRepository;
    @Mock
    private PillarService pillarService;
    @Mock
    private PartnerInstitutionService partnerInstitutionService;

    private FeedbackService service;

    @BeforeEach
    void setUp() {
        FeedbackProperties properties = new FeedbackProperties(List.of("WAITED_TOO_LONG", "ASKED_TO_PAY"),
                List.of("MY_PROGRAMME", "NEED_HELP"), List.of("MORNING", "EVENING"), List.of("en", "sw"),
                Map.of("USEFUL", List.of("YES", "SOMEWHAT", "NO")), Map.of("ussd", 120, "whatsapp", 500));
        service = new FeedbackService(feedbackRepository, followUpRepository, pillarService, partnerInstitutionService, properties);

        when(pillarService.findCodesById()).thenReturn(Map.of(VAWG, "VAWG", WEE, "WEE", SRHR, "SRHR"));
        when(partnerInstitutionService.isActive(CLINIC)).thenReturn(true);
        when(feedbackRepository.findBySourceRef(anyString())).thenReturn(Optional.empty());
        when(feedbackRepository.existsByReference(anyString())).thenReturn(false);
        when(feedbackRepository.findActiveRatings(anyInt(), any(), anyInt())).thenReturn(List.of());
        when(feedbackRepository.saveAndFlush(any(Feedback.class))).thenAnswer(call -> {
            Feedback saved = call.getArgument(0);
            if (saved.getId() == null) saved.setId(91);
            return saved;
        });
        when(followUpRepository.saveAndFlush(any(FeedbackFollowUp.class))).thenAnswer(call -> call.getArgument(0));
    }

    /** An identified participant rating an SRHR session over USSD. */
    private static FeedbackSubmissionDto.FeedbackSubmissionDtoBuilder sessionRating() {
        return FeedbackSubmissionDto.builder().sourceRef("ussd:5b1c:SESSION_RATING").reference("K7Q2MX").type(FeedbackType.SESSION_RATING)
                .channel(FeedbackChannel.USSD).identifiedBy(IdentifiedBy.PHONE).participantId(PARTICIPANT).pillarId(SRHR)
                .subjectType(FeedbackSubject.ACTIVITY_SESSION).subjectId(SESSION).rating(4).answers(Map.of("USEFUL", "YES")).language("en").submittedAt(NOW);
    }

    /** An anonymous problem report about a clinic, asking for a call. */
    private static FeedbackSubmissionDto.FeedbackSubmissionDtoBuilder problem() {
        return FeedbackSubmissionDto.builder().sourceRef("ussd:9d2e:ACCESS_CHALLENGE").reference("K7Q2MZ").type(FeedbackType.ACCESS_CHALLENGE)
                .channel(FeedbackChannel.USSD).identifiedBy(IdentifiedBy.NONE).partnerInstitutionId(CLINIC).categoryCode("WAITED_TOO_LONG")
                .safeToCall(true).callbackPhone("0712345678").callbackTime("MORNING").language("sw").submittedAt(NOW);
    }

    private Feedback savedFeedback() {
        ArgumentCaptor<Feedback> saved = ArgumentCaptor.forClass(Feedback.class);
        verify(feedbackRepository).saveAndFlush(saved.capture());
        return saved.getValue();
    }

    private void assertRefused(final FeedbackSubmissionDto submission, final String field) {
        assertThatThrownBy(() -> service.submit(submission, OPERATION)).isInstanceOfSatisfying(ValidationException.class,
                e -> assertThat(e.getErrors().getFirst().field()).isEqualTo(field));
        verify(feedbackRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a save is audited with the submission as payload and the channel's operation as endpoint, never the caller token")
    void audited() throws Exception {
        Auditable auditable = FeedbackService.class.getMethod("submit", FeedbackSubmissionDto.class, String.class)
                .getAnnotation(Auditable.class);

        assertThat(auditable.payloadIndex()).isZero();
        assertThat(auditable.endpointIndex()).isEqualTo(1);
    }

    @Nested
    @DisplayName("Saving")
    class Saving {

        @Test
        @DisplayName("a session rating is saved once, with its links, and returns its reference (R1)")
        void savesOneRow() {
            FeedbackReceiptDto receipt = service.submit(sessionRating().build(), OPERATION);

            assertThat(receipt).isEqualTo(new FeedbackReceiptDto(91, "K7Q2MX", false));
            Feedback saved = savedFeedback();
            assertThat(saved.getFeedbackType()).isEqualTo(FeedbackType.SESSION_RATING);
            assertThat(saved.getSourceChannel()).isEqualTo(FeedbackChannel.USSD);
            assertThat(saved.getIdentifiedBy()).isEqualTo(IdentifiedBy.PHONE);
            assertThat(saved.getParticipantId()).isEqualTo(PARTICIPANT);
            assertThat(saved.getPillarId()).isEqualTo(SRHR);
            assertThat(saved.getSubjectType()).isEqualTo(FeedbackSubject.ACTIVITY_SESSION);
            assertThat(saved.getSubjectId()).isEqualTo(SESSION);
            assertThat(saved.getRating()).isEqualTo(4);
            assertThat(saved.getAnswers()).containsEntry("USEFUL", "YES");
            assertThat(saved.getSubmittedAt()).isEqualTo(NOW);
            assertThat(saved.getSourceRef()).isEqualTo("ussd:5b1c:SESSION_RATING");
        }

        @Test
        @DisplayName("a submission already saved returns the first reference and saves nothing (R2)")
        void replay() {
            Feedback earlier = new Feedback();
            earlier.setId(55);
            earlier.setReference("AB12CD");
            when(feedbackRepository.findBySourceRef("ussd:5b1c:SESSION_RATING")).thenReturn(Optional.of(earlier));

            assertThat(service.submit(sessionRating().build(), OPERATION)).isEqualTo(new FeedbackReceiptDto(55, "AB12CD", true));
            verify(feedbackRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("two retries racing on the same submission: the loser returns the winner's reference (R2)")
        void raceOnSourceRef() {
            Feedback winner = new Feedback();
            winner.setId(56);
            winner.setReference("K7Q2MX");
            when(feedbackRepository.saveAndFlush(any(Feedback.class))).thenThrow(new DataIntegrityViolationException("ux_feedback_source_ref"));
            when(feedbackRepository.findBySourceRef("ussd:5b1c:SESSION_RATING")).thenReturn(Optional.empty(), Optional.of(winner));

            assertThat(service.submit(sessionRating().build(), OPERATION)).isEqualTo(new FeedbackReceiptDto(56, "K7Q2MX", true));
        }

        @Test
        @DisplayName("a reference already used by other feedback → 422 DUPLICATE on reference (R9)")
        void referenceClash() {
            when(feedbackRepository.existsByReference("K7Q2MX")).thenReturn(true);

            assertThatThrownBy(() -> service.submit(sessionRating().build(), OPERATION)).isInstanceOfSatisfying(ValidationException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE);
                assertThat(e.getErrors().getFirst().field()).isEqualTo("reference");
            });
        }
    }

    @Nested
    @DisplayName("Safety")
    class Safety {

        @Test
        @DisplayName("a VAWG counselling session can be rated, in the VAWG pillar (R3)")
        void ratesVawgCounselling() {
            service.submit(sessionRating().pillarId(VAWG).subjectType(FeedbackSubject.COUNSELLING_SESSION).subjectId(301).build(), OPERATION);

            Feedback saved = savedFeedback();
            assertThat(saved.getPillarId()).isEqualTo(VAWG);
            assertThat(saved.getSubjectType()).isEqualTo(FeedbackSubject.COUNSELLING_SESSION);
            assertThat(saved.getSubjectId()).isEqualTo(301);
        }

        @Test
        @DisplayName("a VAWG service outside the VAWG pillar, or a training outside WEE → 422 on subjectType (R3)")
        void subjectMatchesPillar() {
            assertRefused(sessionRating().subjectType(FeedbackSubject.COURT_SESSION).subjectId(5).build(), "subjectType");
            assertRefused(sessionRating().subjectType(FeedbackSubject.TRAINING_ENROLLMENT).subjectId(5).build(), "subjectType");
        }

        @Test
        @DisplayName("a programme, group or rated subject with no pillar is refused, so every row is narrowed to its pillar (R3)")
        void programmeLinkNeedsPillar() {
            assertRefused(sessionRating().pillarId(null).build(), "pillarId");
            assertRefused(FeedbackSubmissionDto.builder().sourceRef("s").reference("R1R1R1").type(FeedbackType.PROGRAMME_FEEDBACK)
                    .channel(FeedbackChannel.USSD).identifiedBy(IdentifiedBy.PHONE).participantId(PARTICIPANT).programmeGroupId(31)
                    .rating(2).language("en").submittedAt(NOW).build(), "pillarId");
        }

        @Test
        @DisplayName("a call-back number is kept only when the caller said it is safe to call (R5)")
        void callbackOnlyWhenSafe() {
            service.submit(problem().safeToCall(false).build(), OPERATION);

            Feedback saved = savedFeedback();
            assertThat(saved.getCallbackPhone()).isNull();
            assertThat(saved.getCallbackTime()).isNull();
        }

        @Test
        @DisplayName("a safe call-back number on a problem report is kept (R5)")
        void keepsSafeCallback() {
            service.submit(problem().build(), OPERATION);

            assertThat(savedFeedback().getCallbackPhone()).isEqualTo("0712345678");
        }

        @Test
        @DisplayName("a call-back number on a rating, or in the wrong format → 422 on callbackPhone")
        void callbackOnlyOnFollowedUpTypes() {
            assertRefused(sessionRating().safeToCall(true).callbackPhone("0712345678").build(), "callbackPhone");
            assertRefused(problem().callbackPhone("0712***678").build(), "callbackPhone");
        }
    }

    @Nested
    @DisplayName("Follow-ups")
    class FollowUps {

        @Test
        @DisplayName("a problem report and a call-back request start a NEW follow-up; a rating doesn't (R4)")
        void startsFollowUp() {
            service.submit(problem().build(), OPERATION);
            service.submit(FeedbackSubmissionDto.builder().sourceRef("ussd:x:FOLLOW_UP_REQUEST").reference("K7Q2N2")
                    .type(FeedbackType.FOLLOW_UP_REQUEST).channel(FeedbackChannel.USSD).identifiedBy(IdentifiedBy.NONE)
                    .categoryCode("NEED_HELP").language("en").submittedAt(NOW).build(), OPERATION);
            service.submit(sessionRating().sourceRef("ussd:y:SESSION_RATING").reference("K7Q2N3").build(), OPERATION);

            ArgumentCaptor<FeedbackFollowUp> followUps = ArgumentCaptor.forClass(FeedbackFollowUp.class);
            verify(followUpRepository, times(2)).saveAndFlush(followUps.capture());
            assertThat(followUps.getAllValues()).allSatisfy(followUp -> {
                assertThat(followUp.getFeedbackId()).isEqualTo(91);
                assertThat(followUp.getFollowUpStatus()).isEqualTo(FollowUpStatus.NEW);
            });
        }
    }

    @Nested
    @DisplayName("Validation")
    class Validation {

        @Test
        @DisplayName("a rating outside 1–5, missing where the type takes one, or sent where it doesn't → 422 on rating (R6)")
        void rating() {
            assertRefused(sessionRating().rating(6).build(), "rating");
            assertRefused(sessionRating().rating(0).build(), "rating");
            assertRefused(sessionRating().rating(null).build(), "rating");
            assertRefused(problem().rating(3).build(), "rating");
        }

        @Test
        @DisplayName("a category not in the configured list, or missing on a problem report → 422 on categoryCode (R6)")
        void category() {
            assertRefused(problem().categoryCode("UNKNOWN").build(), "categoryCode");
            assertRefused(problem().categoryCode(null).build(), "categoryCode");
            assertRefused(sessionRating().categoryCode("WAITED_TOO_LONG").build(), "categoryCode");
        }

        @Test
        @DisplayName("an unknown question or answer, call-back time or language → 422 naming it (R6)")
        void codes() {
            assertRefused(sessionRating().answers(Map.of("USEFUL", "MAYBE")).build(), "answers");
            assertRefused(sessionRating().answers(Map.of("FAVOURITE_COLOUR", "BLUE")).build(), "answers");
            assertRefused(problem().callbackTime("MIDNIGHT").build(), "callbackTime");
            assertRefused(sessionRating().language("fr").build(), "language");
        }

        @Test
        @DisplayName("a comment longer than the channel allows → 422 on comment; WhatsApp allows more than USSD (R6)")
        void commentCap() {
            assertRefused(sessionRating().comment("x".repeat(121)).build(), "comment");

            service.submit(sessionRating().channel(FeedbackChannel.WHATSAPP).comment("x".repeat(121)).build(), OPERATION);
            assertThat(savedFeedback().getComment()).hasSize(121);
        }

        @Test
        @DisplayName("programme feedback and session ratings need an identified participant; the other types may be anonymous (R7)")
        void participantRequired() {
            assertRefused(sessionRating().identifiedBy(IdentifiedBy.NONE).participantId(null).build(), "participantId");

            service.submit(problem().build(), OPERATION);
            assertThat(savedFeedback().getParticipantId()).isNull();
        }

        @Test
        @DisplayName("anonymous with a participant, or identified without one → 422 on identifiedBy")
        void identificationMatchesParticipant() {
            assertRefused(problem().participantId(PARTICIPANT).build(), "identifiedBy");
            assertRefused(problem().identifiedBy(IdentifiedBy.ID_NUMBER).build(), "identifiedBy");
        }

        @Test
        @DisplayName("a facility rating needs an active partner institution → 422 on partnerInstitutionId")
        void facility() {
            FeedbackSubmissionDto.FeedbackSubmissionDtoBuilder facility = FeedbackSubmissionDto.builder().sourceRef("f").reference("F4F4F4")
                    .type(FeedbackType.FACILITY_EXPERIENCE).channel(FeedbackChannel.USSD).identifiedBy(IdentifiedBy.NONE).rating(3)
                    .language("en").submittedAt(NOW);
            assertRefused(facility.build(), "partnerInstitutionId");
            assertRefused(facility.partnerInstitutionId(99).build(), "partnerInstitutionId");
        }

        @Test
        @DisplayName("a rating names what it rates; other types don't → 422 on subjectType")
        void subject() {
            assertRefused(sessionRating().subjectType(null).build(), "subjectType");
            assertRefused(sessionRating().subjectId(null).build(), "subjectType");
            assertRefused(problem().subjectType(FeedbackSubject.ACTIVITY_SESSION).subjectId(5).build(), "subjectType");
        }

        @Test
        @DisplayName("the source key, reference, type, channel and time are required")
        void required() {
            assertRefused(sessionRating().sourceRef(" ").build(), "sourceRef");
            assertRefused(sessionRating().reference("k7").build(), "reference");
            assertRefused(sessionRating().submittedAt(null).build(), "submittedAt");
        }
    }

    @Nested
    @DisplayName("Rating the same session again")
    class Rerating {

        @Test
        @DisplayName("the newer rating replaces the earlier one, which stops counting (R8)")
        void replacesEarlier() {
            Feedback earlier = new Feedback();
            earlier.setId(40);
            when(feedbackRepository.findActiveRatings(PARTICIPANT, FeedbackSubject.ACTIVITY_SESSION, SESSION)).thenReturn(List.of(earlier));

            service.submit(sessionRating().build(), OPERATION);

            assertThat(earlier.getStatus()).isEqualTo("INACTIVE");
            assertThat(earlier.getStatusDescription()).isEqualTo("Replaced by a newer rating.");
            verify(feedbackRepository).saveAll(List.of(earlier));
        }
    }
}
