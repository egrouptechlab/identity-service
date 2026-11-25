package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.audit.write.AuditAction;
import com.egroup.creawmerl.platform.audit.write.AuditWriter;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackCallbackDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackFiltersDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackPageResponseDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackQuery;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackResponseDto;
import com.egroup.creawmerl.platform.feedback.dto.UpdateFollowUpDto;
import com.egroup.creawmerl.platform.feedback.mapper.FeedbackMapper;
import com.egroup.creawmerl.platform.feedback.model.Feedback;
import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackFollowUp;
import com.egroup.creawmerl.platform.feedback.model.FeedbackType;
import com.egroup.creawmerl.platform.feedback.model.FollowUpStatus;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackFollowUpRepository;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackRepository;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.support.SignedInUser;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Feedback handling: reading, follow-ups and call-back numbers")
class FeedbackHandlingServicesTest {

    private static final int WEE = 2;
    private static final int SRHR = 3;
    private static final int CALLER = 4;
    private static final int COLLEAGUE = 5;
    private static final int PARTICIPANT = 7;
    private static final Instant NOW = Instant.parse("2026-11-07T08:00:00Z");

    @Mock
    private FeedbackRepository feedbackRepository;
    @Mock
    private FeedbackFollowUpRepository followUpRepository;
    @Mock
    private PermissionEvaluator permissionEvaluator;
    @Mock
    private LiveEnrollmentService liveEnrollments;
    @Mock
    private ParticipantDirectoryService participantDirectory;
    @Mock
    private PillarService pillarService;
    @Mock
    private PartnerInstitutionService partnerInstitutionService;
    @Mock
    private LocationService locationService;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private AuditWriter auditWriter;

    private FeedbackQueryService queryService;
    private FeedbackFollowUpService followUpService;
    private FeedbackCallbackService callbackService;

    @BeforeEach
    void setUp() {
        FeedbackAccess access = new FeedbackAccess(permissionEvaluator);
        queryService = new FeedbackQueryService(feedbackRepository, followUpRepository, access, liveEnrollments,
                participantDirectory, pillarService, partnerInstitutionService, locationService, userDirectoryService, new FeedbackMapper());
        followUpService = new FeedbackFollowUpService(queryService, followUpRepository, access, Clock.fixed(NOW, ZoneOffset.UTC));
        callbackService = new FeedbackCallbackService(queryService, access, auditWriter);

        SignedInUser.signIn(CALLER);
        when(permissionEvaluator.findPillarsWith(any())).thenReturn(PillarScope.ALL);
        when(permissionEvaluator.holds(any(), anyInt())).thenReturn(true);
        when(permissionEvaluator.holdsAnywhere(any())).thenReturn(true);
        when(pillarService.findNamesById()).thenReturn(Map.of(WEE, "Women's Economic Empowerment", SRHR, "SRHR"));
        when(participantDirectory.findParticipantNames(anyCollection())).thenReturn(Map.of(PARTICIPANT, "Wanjiru Kamau"));
        when(liveEnrollments.findLiveEnrolments(anyCollection())).thenReturn(Map.of(PARTICIPANT,
                List.of(ParticipantEnrolmentDto.builder().id(41).pillarId(WEE).status("ACTIVE").build())));
        when(partnerInstitutionService.findNames(anyCollection())).thenReturn(Map.of());
        when(locationService.findCountyNames(anyCollection())).thenReturn(Map.of());
        when(userDirectoryService.findFullNames(anyCollection())).thenReturn(Map.of(CALLER, "Amina Otieno", COLLEAGUE, "Brian Mwangi"));
        when(followUpRepository.findByFeedbackIdIn(anyCollection())).thenReturn(List.of());
        when(followUpRepository.saveAndFlush(any(FeedbackFollowUp.class))).thenAnswer(call -> call.getArgument(0));
        when(feedbackRepository.findVisible(any(), any())).thenReturn(new PageImpl<>(List.of()));
    }

    /** A stored problem report in {@code pillarId} (null for none), from the participant, with a safe call-back number. */
    private Feedback stored(final Integer pillarId) {
        Feedback feedback = new Feedback();
        feedback.setId(91);
        feedback.setReference("K7Q2MZ");
        feedback.setFeedbackType(FeedbackType.ACCESS_CHALLENGE);
        feedback.setSourceChannel(FeedbackChannel.USSD);
        feedback.setIdentifiedBy(IdentifiedBy.PHONE);
        feedback.setParticipantId(PARTICIPANT);
        feedback.setPillarId(pillarId);
        feedback.setCategoryCode("WAITED_TOO_LONG");
        feedback.setCallbackPhone("0712345678");
        feedback.setCallbackTime("MORNING");
        feedback.setSubmittedAt(NOW);
        when(feedbackRepository.findById(91)).thenReturn(Optional.of(feedback));
        return feedback;
    }

    private FeedbackFollowUp followUp(final FollowUpStatus status, final Integer assignedTo, final String notes) {
        FeedbackFollowUp followUp = new FeedbackFollowUp();
        followUp.setId(12);
        followUp.setFeedbackId(91);
        followUp.setFollowUpStatus(status);
        followUp.setAssignedTo(assignedTo);
        followUp.setNotes(notes);
        when(followUpRepository.findByFeedbackId(91)).thenReturn(Optional.of(followUp));
        when(followUpRepository.findByFeedbackIdIn(anyCollection())).thenReturn(List.of(followUp));
        return followUp;
    }

    /** The caller holds {@code code} for these pillars only. */
    private void onlyIn(final PermissionCode code, final Integer... pillarIds) {
        PillarScope scope = new PillarScope(false, Set.of(pillarIds));
        when(permissionEvaluator.findPillarsWith(code)).thenReturn(scope);
        when(permissionEvaluator.holds(eq(code), anyInt())).thenAnswer(call -> scope.includes(call.getArgument(1)));
        when(permissionEvaluator.holdsAnywhere(code)).thenReturn(pillarIds.length > 0);
    }

    private static void assertRefusedOn(final Runnable call, final String field) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ValidationException.class,
                e -> assertThat(e.getErrors().getFirst().field()).isEqualTo(field));
    }

    @Nested
    @DisplayName("Reading")
    class Reading {

        @Test
        @DisplayName("the list asks only for the caller's pillars (plus rows with no pillar), with each filter resolved (R10)")
        void listNarrowedAndFiltered() {
            onlyIn(PermissionCode.FEEDBACK_READ, WEE);
            FeedbackFiltersDto filters = new FeedbackFiltersDto();
            filters.setType(FeedbackType.ACCESS_CHALLENGE);
            filters.setFollowUpStatus(FollowUpStatus.NEW);
            filters.setAssignedToMe(true);
            filters.setSearch(" k7q2mz ");
            filters.setFrom(LocalDate.of(2026, 10, 1));
            filters.setTo(LocalDate.of(2026, 10, 31));

            queryService.listFeedback(filters);

            ArgumentCaptor<FeedbackQuery> query = ArgumentCaptor.forClass(FeedbackQuery.class);
            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(feedbackRepository).findVisible(query.capture(), pageable.capture());
            assertThat(query.getValue().allPillars()).isFalse();
            assertThat(query.getValue().pillarIds()).containsExactly(WEE);
            assertThat(query.getValue().type()).isEqualTo(FeedbackType.ACCESS_CHALLENGE);
            assertThat(query.getValue().followUpStatus()).isEqualTo("NEW");
            assertThat(query.getValue().assignedTo()).isEqualTo(CALLER);
            assertThat(query.getValue().reference()).isEqualTo("K7Q2MZ");
            assertThat(query.getValue().from()).isEqualTo(Instant.parse("2026-09-30T21:00:00Z"));
            assertThat(query.getValue().to()).isEqualTo(Instant.parse("2026-10-31T21:00:00Z"));
            assertThat(pageable.getValue().getSort().getOrderFor("submittedAt").isDescending()).isTrue();
        }

        @Test
        @DisplayName("a start date after the end date → 422 on from")
        void dateOrder() {
            FeedbackFiltersDto filters = new FeedbackFiltersDto();
            filters.setFrom(LocalDate.of(2026, 11, 2));
            filters.setTo(LocalDate.of(2026, 11, 1));

            assertRefusedOn(() -> queryService.listFeedback(filters), "from");
        }

        @Test
        @DisplayName("facet=followUpStatus counts every status, zero included; another facet → 422")
        void facet() {
            when(feedbackRepository.countVisibleByFollowUpStatus(any())).thenReturn(List.<Object[]>of(new Object[]{"NEW", 3L}));
            FeedbackFiltersDto filters = new FeedbackFiltersDto();
            filters.setFacet("followUpStatus");

            FeedbackPageResponseDto page = queryService.listFeedback(filters);

            assertThat(page.getFacets().get("followUpStatus")).containsExactly(Map.entry("NEW", 3L), Map.entry("IN_PROGRESS", 0L),
                    Map.entry("RESOLVED", 0L), Map.entry("CLOSED", 0L));
            filters.setFacet("status");
            assertRefusedOn(() -> queryService.listFeedback(filters), "facet");
        }

        @Test
        @DisplayName("another pillar's feedback is 404; feedback with no pillar is readable by any feedback reader (R10)")
        void getNarrowed() {
            onlyIn(PermissionCode.FEEDBACK_READ, WEE);
            stored(SRHR);
            assertThatThrownBy(() -> queryService.getFeedback(91)).isInstanceOf(NotFoundException.class);

            stored(null);
            assertThat(queryService.getFeedback(91).getId()).isEqualTo(91);
        }

        @Test
        @DisplayName("deleted feedback is 404")
        void deleted() {
            stored(WEE).setDeleted(true);
            assertThatThrownBy(() -> queryService.getFeedback(91)).isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("the call-back number is only ever masked when reading feedback")
        void maskedPhone() {
            stored(WEE);
            FeedbackResponseDto feedback = queryService.getFeedback(91);

            assertThat(feedback.isHasCallback()).isTrue();
            assertThat(feedback.getMaskedCallbackPhone()).isEqualTo("0712***678");
            assertThat(feedback.getCallbackTime()).isEqualTo("MORNING");
        }

        @Test
        @DisplayName("the participant's name shows only to a caller who can read one of their pillars (R15)")
        void participantName() {
            stored(null);
            onlyIn(PermissionCode.PARTICIPANT_READ, WEE);
            assertThat(queryService.getFeedback(91).getParticipantName()).isEqualTo("Wanjiru Kamau");

            onlyIn(PermissionCode.PARTICIPANT_READ, SRHR);
            assertThat(queryService.getFeedback(91).getParticipantName()).isNull();
        }

        @Test
        @DisplayName("a follow-up comes with the feedback, with its people named")
        void followUpShown() {
            stored(WEE);
            followUp(FollowUpStatus.IN_PROGRESS, COLLEAGUE, "Called the clinic");

            FeedbackResponseDto feedback = queryService.getFeedback(91);

            assertThat(feedback.getFollowUp().status()).isEqualTo(FollowUpStatus.IN_PROGRESS);
            assertThat(feedback.getFollowUp().assignedTo().name()).isEqualTo("Brian Mwangi");
            assertThat(feedback.getFollowUp().notes()).isEqualTo("Called the clinic");
        }
    }

    @Nested
    @DisplayName("Follow-ups")
    class FollowUps {

        @Test
        @DisplayName("a follow-up moves forward, and records who handled it and when (R11, R13)")
        void forward() {
            stored(WEE);
            FeedbackFollowUp followUp = followUp(FollowUpStatus.NEW, null, null);

            followUpService.updateFollowUp(91, new UpdateFollowUpDto(FollowUpStatus.IN_PROGRESS, true, null));

            assertThat(followUp.getFollowUpStatus()).isEqualTo(FollowUpStatus.IN_PROGRESS);
            assertThat(followUp.getAssignedTo()).isEqualTo(CALLER);
            assertThat(followUp.getLastHandledBy()).isEqualTo(CALLER);
            assertThat(followUp.getLastHandledAt()).isEqualTo(NOW);
            verify(followUpRepository).saveAndFlush(followUp);
        }

        @Test
        @DisplayName("resolving needs notes, and records when it was resolved; it may skip straight from NEW (R11)")
        void resolve() {
            stored(WEE);
            FeedbackFollowUp followUp = followUp(FollowUpStatus.NEW, null, null);
            assertRefusedOn(() -> followUpService.updateFollowUp(91, new UpdateFollowUpDto(FollowUpStatus.RESOLVED, null, null)), "notes");

            followUpService.updateFollowUp(91, new UpdateFollowUpDto(FollowUpStatus.RESOLVED, null, " Clinic called back the caller "));

            assertThat(followUp.getFollowUpStatus()).isEqualTo(FollowUpStatus.RESOLVED);
            assertThat(followUp.getNotes()).isEqualTo("Clinic called back the caller");
            assertThat(followUp.getResolvedAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("a follow-up never goes back, and CLOSED is final (R11)")
        void neverBack() {
            stored(WEE);
            followUp(FollowUpStatus.RESOLVED, CALLER, "Done");
            assertRefusedOn(() -> followUpService.updateFollowUp(91, new UpdateFollowUpDto(FollowUpStatus.IN_PROGRESS, null, null)), "status");

            followUp(FollowUpStatus.CLOSED, CALLER, "Done");
            assertRefusedOn(() -> followUpService.updateFollowUp(91, new UpdateFollowUpDto(null, null, "More notes")), "status");
        }

        @Test
        @DisplayName("only the assignee lets a follow-up go; anyone may take an unassigned one (R12)")
        void assigning() {
            stored(WEE);
            followUp(FollowUpStatus.IN_PROGRESS, COLLEAGUE, null);
            assertRefusedOn(() -> followUpService.updateFollowUp(91, new UpdateFollowUpDto(null, false, null)), "assignToMe");

            FeedbackFollowUp mine = followUp(FollowUpStatus.IN_PROGRESS, CALLER, null);
            followUpService.updateFollowUp(91, new UpdateFollowUpDto(null, false, null));
            assertThat(mine.getAssignedTo()).isNull();
        }

        @Test
        @DisplayName("an empty change, or feedback with no follow-up → 422")
        void nothingToChange() {
            stored(WEE);
            followUp(FollowUpStatus.NEW, null, null);
            assertRefusedOn(() -> followUpService.updateFollowUp(91, new UpdateFollowUpDto(null, null, null)), "status");

            when(followUpRepository.findByFeedbackId(91)).thenReturn(Optional.empty());
            assertRefusedOn(() -> followUpService.updateFollowUp(91, new UpdateFollowUpDto(FollowUpStatus.IN_PROGRESS, null, null)), "followUp");
        }

        @Test
        @DisplayName("working a follow-up needs FEEDBACK_UPDATE for the feedback's pillar → else 403")
        void needsUpdateCode() {
            stored(WEE);
            followUp(FollowUpStatus.NEW, null, null);
            onlyIn(PermissionCode.FEEDBACK_UPDATE, SRHR);

            assertThatThrownBy(() -> followUpService.updateFollowUp(91, new UpdateFollowUpDto(FollowUpStatus.IN_PROGRESS, null, null)))
                    .isInstanceOf(ForbiddenException.class);
            verify(followUpRepository, never()).saveAndFlush(any());
        }
    }

    @Nested
    @DisplayName("Call-back numbers")
    class Callbacks {

        @Test
        @DisplayName("opening a call-back number returns it and writes one REVEAL audit row (R14)")
        void reveal() {
            stored(WEE);

            FeedbackCallbackDto callback = callbackService.revealCallback(91);

            assertThat(callback).isEqualTo(new FeedbackCallbackDto("0712345678", "MORNING"));
            verify(auditWriter).recordChange(Feedback.TABLE, 91, AuditAction.REVEAL, null, null);
        }

        @Test
        @DisplayName("no call-back number → 404, and nothing is audited (R14)")
        void noNumber() {
            stored(WEE).setCallbackPhone(null);

            assertThatThrownBy(() -> callbackService.revealCallback(91)).isInstanceOf(NotFoundException.class);
            verify(auditWriter, never()).recordChange(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("without FEEDBACK_UPDATE for the pillar, or anywhere for feedback with no pillar → 403 (R14)")
        void needsUpdateCode() {
            onlyIn(PermissionCode.FEEDBACK_UPDATE, SRHR);
            stored(WEE);
            assertThatThrownBy(() -> callbackService.revealCallback(91)).isInstanceOf(ForbiddenException.class);

            onlyIn(PermissionCode.FEEDBACK_UPDATE);
            stored(null);
            assertThatThrownBy(() -> callbackService.revealCallback(91)).isInstanceOf(ForbiddenException.class);
            verify(auditWriter, never()).recordChange(any(), any(), any(), any(), any());
        }
    }
}
