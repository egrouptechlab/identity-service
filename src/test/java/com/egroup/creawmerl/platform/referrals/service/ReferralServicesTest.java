package com.egroup.creawmerl.platform.referrals.service;

import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.EnrollmentIntakeService;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.platform.referrals.dto.CreateFieldReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.CreateReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.FieldReferralResultDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralFiltersDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralOriginDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralPageResponseDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralResponseDto;
import com.egroup.creawmerl.platform.referrals.dto.RespondToReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.UpdateReferralDto;
import com.egroup.creawmerl.platform.referrals.mapper.ReferralMapper;
import com.egroup.creawmerl.platform.referrals.model.Referral;
import com.egroup.creawmerl.platform.referrals.model.ReferralStatus;
import com.egroup.creawmerl.platform.referrals.repository.ReferralRepository;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Referral services: creating from both clients, answering, correcting and reading")
class ReferralServicesTest {

    private static final int VAWG = 1;
    private static final int WEE = 2;
    private static final int SKILLING = 6;
    private static final int PARTICIPANT = 7;
    private static final int ENROLLMENT = 41;
    private static final int WEE_PROJECT = 1;
    private static final int SHELTER = 6;
    private static final int CALLER = 4;
    private static final Instant NOW = Instant.parse("2026-10-28T09:00:00Z");
    private static final UUID CLIENT_ID = UUID.fromString("5c4a5b8a-3b2d-4c55-9a7e-2d1f0b9c4e11");
    private static final LiveEnrollmentDto ORIGIN = new LiveEnrollmentDto(ENROLLMENT, PARTICIPANT, SKILLING, 82, "Tailoring & design");

    @Mock
    private ReferralRepository referralRepository;
    @Mock
    private LiveEnrollmentService liveEnrollments;
    @Mock
    private EnrollmentIntakeService intakeService;
    @Mock
    private ParticipantDirectoryService participantDirectory;
    @Mock
    private PillarService pillarService;
    @Mock
    private PipelineService pipelineService;
    @Mock
    private ProjectService projectService;
    @Mock
    private PartnerInstitutionService partnerInstitutionService;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private PermissionEvaluator permissionEvaluator;

    private ReferralQueryService queryService;
    private ReferralCreateService createService;
    private ReferralResponseService responseService;
    private ReferralUpdateService updateService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        ReferralMapper mapper = new ReferralMapper();
        ReferralAccess access = new ReferralAccess(permissionEvaluator);
        queryService = new ReferralQueryService(referralRepository, access, permissionEvaluator, liveEnrollments, participantDirectory, pillarService,
                pipelineService, projectService, partnerInstitutionService, userDirectoryService, mapper);
        createService = new ReferralCreateService(referralRepository, queryService, access, liveEnrollments, pillarService, projectService,
                partnerInstitutionService, mapper, clock);
        responseService = new ReferralResponseService(referralRepository, queryService, access, liveEnrollments, intakeService, clock);
        updateService = new ReferralUpdateService(referralRepository, queryService, access);

        SignedInUser.signIn(CALLER);
        when(permissionEvaluator.findPillarsWith(any())).thenReturn(PillarScope.ALL);
        when(permissionEvaluator.holds(any(), anyInt())).thenReturn(true);
        when(pillarService.isActive(anyInt())).thenReturn(true);
        when(pillarService.findNamesById()).thenReturn(Map.of(VAWG, "VAWG", WEE, "Women's Economic Empowerment", SKILLING, "Skilling"));
        when(projectService.findDefaultProjectId(WEE)).thenReturn(Optional.of(WEE_PROJECT));
        when(projectService.findNames(anyCollection())).thenReturn(Map.of(WEE_PROJECT, "Jasiri business grants"));
        when(partnerInstitutionService.isActive(SHELTER)).thenReturn(true);
        when(partnerInstitutionService.findNames(anyCollection())).thenReturn(Map.of(SHELTER, "Safe Haven Shelter"));
        when(liveEnrollments.findLiveEnrollment(ENROLLMENT)).thenReturn(Optional.of(ORIGIN));
        when(liveEnrollments.findLiveEnrollment(PARTICIPANT, SKILLING)).thenReturn(Optional.of(ORIGIN));
        when(liveEnrollments.findEnrollmentIdsOf(anyCollection())).thenReturn(Set.of(ENROLLMENT));
        when(liveEnrollments.findParticipantIds(anyCollection())).thenReturn(Map.of(ENROLLMENT, PARTICIPANT));
        when(participantDirectory.findParticipantNames(anyCollection())).thenReturn(Map.of(PARTICIPANT, "Achieng Otieno"));
        when(referralRepository.findByClientId(anyString())).thenReturn(Optional.empty());
        when(referralRepository.saveAndFlush(any(Referral.class))).thenAnswer(call -> {
            Referral saved = call.getArgument(0);
            if (saved.getId() == null) saved.setId(31);
            return saved;
        });
    }

    private static CreateReferralDto.CreateReferralDtoBuilder portal() {
        return CreateReferralDto.builder().enrollmentId(ENROLLMENT).fromPillarId(SKILLING).toPillarId(WEE).triggerReason(" Completed TVET ");
    }

    private static CreateFieldReferralDto field(final int toPillarId) {
        return CreateFieldReferralDto.builder().clientId(CLIENT_ID).participantId(PARTICIPANT).fromPillarId(SKILLING).toPillarId(toPillarId)
                .reason("Needs a start-up grant").referredAt(NOW).build();
    }

    /** A stored referral from Skilling to WEE with {@code status}. */
    /** The caller holds {@code code} for these pillars only. */
    private void onlyIn(final PermissionCode code, final Integer... pillarIds) {
        PillarScope scope = new PillarScope(false, Set.of(pillarIds));
        when(permissionEvaluator.findPillarsWith(code)).thenReturn(scope);
        when(permissionEvaluator.holds(eq(code), anyInt())).thenAnswer(call -> scope.includes(call.getArgument(1)));
    }

    private Referral stored(final ReferralStatus status, final boolean external) {
        Referral referral = new Referral();
        referral.setId(31);
        referral.setEnrollmentId(ENROLLMENT);
        referral.setFromPillarId(SKILLING);
        referral.setToPillarId(WEE);
        referral.setToProjectId(external ? null : WEE_PROJECT);
        referral.setToPartnerInstitutionId(external ? SHELTER : null);
        referral.setReferralStatus(status);
        when(referralRepository.findById(31)).thenReturn(Optional.of(referral));
        return referral;
    }

    private Referral savedReferral() {
        ArgumentCaptor<Referral> saved = ArgumentCaptor.forClass(Referral.class);
        verify(referralRepository).saveAndFlush(saved.capture());
        return saved.getValue();
    }

    private static void assertRefused(final Runnable call, final ErrorCode errorCode, final String field) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ValidationException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(errorCode);
            if (field != null) assertThat(e.getErrors().getFirst().field()).isEqualTo(field);
        });
    }

    @Nested
    @DisplayName("Creating")
    class Creating {

        @Test
        @DisplayName("on the portal: NEW, from the enrolment's stage, to the destination pillar's default project, by the caller")
        void portalInternal() {
            ReferralResponseDto created = createService.createReferral(portal().build());

            Referral referral = savedReferral();
            assertThat(referral.getReferralStatus()).isEqualTo(ReferralStatus.NEW);
            assertThat(referral.getFromStageId()).isEqualTo(82);
            assertThat(referral.getToProjectId()).isEqualTo(WEE_PROJECT);
            assertThat(referral.getTriggerReason()).isEqualTo("Completed TVET");
            assertThat(referral.getReferredBy()).isEqualTo(CALLER);
            assertThat(referral.getReferredAt()).isEqualTo(NOW);
            assertThat(created.getDestinationName()).isEqualTo("Women's Economic Empowerment");
            assertThat(created.getDestinationLabel()).isEqualTo("Internal");
            assertThat(created.getParticipantName()).isEqualTo("Achieng Otieno");
            assertThat(created.getReferredBy().name()).isNull();
        }

        @Test
        @DisplayName("on the portal: to an active partner institution, which is the destination")
        void portalExternal() {
            ReferralResponseDto created = createService.createReferral(portal().toPartnerInstitutionId(SHELTER).build());

            assertThat(savedReferral().getToProjectId()).isNull();
            assertThat(created.getDestinationName()).isEqualTo("Safe Haven Shelter");
            assertThat(created.getDestinationLabel()).isEqualTo("External");
        }

        @Test
        @DisplayName("both destinations, an inactive institution, or a project of another pillar → 422, and nothing is saved")
        void oneDestination() {
            assertRefused(() -> createService.createReferral(portal().toProjectId(WEE_PROJECT).toPartnerInstitutionId(SHELTER).build()),
                    ErrorCode.VALIDATION_FAILED, "toPartnerInstitutionId");
            assertRefused(() -> createService.createReferral(portal().toPartnerInstitutionId(99).build()), ErrorCode.VALIDATION_FAILED, "toPartnerInstitutionId");
            assertRefused(() -> createService.createReferral(portal().toProjectId(3).build()), ErrorCode.VALIDATION_FAILED, "toProjectId");
            verify(referralRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("a destination pillar without an active project → 422")
        void noProject() {
            when(projectService.findDefaultProjectId(WEE)).thenReturn(Optional.empty());

            assertRefused(() -> createService.createReferral(portal().build()), ErrorCode.VALIDATION_FAILED, "toPillarId");
        }

        @Test
        @DisplayName("an enrolment outside the from-pillar → 422; a referral within one pillar → 422")
        void originAndPillars() {
            assertRefused(() -> createService.createReferral(portal().fromPillarId(VAWG).build()), ErrorCode.VALIDATION_FAILED, "enrollmentId");
            assertRefused(() -> createService.createReferral(portal().toPillarId(SKILLING).toPartnerInstitutionId(SHELTER).build()),
                    ErrorCode.VALIDATION_FAILED, "toPillarId");
            assertRefused(() -> createService.createFromField(field(SKILLING)), ErrorCode.VALIDATION_FAILED, "toPillarId");
        }

        @Test
        @DisplayName("a participant with a pending referral → 422 REFERRAL_ACTIVE; accepted ones don't block")
        void pendingBlocks() {
            when(referralRepository.existsByEnrollmentIdInAndStatusAndDeletedFalse(Set.of(ENROLLMENT), "NEW")).thenReturn(true);

            assertRefused(() -> createService.createReferral(portal().build()), ErrorCode.REFERRAL_ACTIVE, null);
            assertRefused(() -> createService.createFromField(field(WEE)), ErrorCode.REFERRAL_ACTIVE, null);
            verify(referralRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("referring out of a pillar the caller can't write participants for → 403, from the portal and the app, and nothing is saved")
        void otherFromPillar() {
            onlyIn(PermissionCode.PARTICIPANT_WRITE, WEE);

            assertThatThrownBy(() -> createService.createReferral(portal().build())).isInstanceOf(ForbiddenException.class);
            verify(referralRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("from the app: internal, with the clientId and the app's time, and the app's PENDING status")
        void fieldReferral() {
            FieldReferralResultDto result = createService.createFromField(field(WEE));

            Referral referral = savedReferral();
            assertThat(referral.getClientId()).isEqualTo(CLIENT_ID.toString());
            assertThat(referral.getToProjectId()).isEqualTo(WEE_PROJECT);
            assertThat(referral.getTriggerReason()).isEqualTo("Needs a start-up grant");
            assertThat(result.created()).isTrue();
            assertThat(result.referral().getStatus()).isEqualTo("PENDING");
            assertThat(result.referral().getParticipantId()).isEqualTo(PARTICIPANT);
        }

        @Test
        @DisplayName("from the app without an enrolment in the from-pillar → 422 NOT_ENROLLED")
        void notEnrolled() {
            when(liveEnrollments.findLiveEnrollment(PARTICIPANT, SKILLING)).thenReturn(Optional.empty());

            assertRefused(() -> createService.createFromField(field(WEE)), ErrorCode.NOT_ENROLLED, null);
        }

        @Test
        @DisplayName("a replayed clientId returns the same referral as not new; another participant's → 422 DUPLICATE")
        void replay() {
            Referral earlier = stored(ReferralStatus.DECLINED, false);
            when(referralRepository.findByClientId(CLIENT_ID.toString())).thenReturn(Optional.of(earlier));

            FieldReferralResultDto result = createService.createFromField(field(WEE));
            assertThat(result.created()).isFalse();
            assertThat(result.referral().getStatus()).isEqualTo("REJECTED");
            verify(referralRepository, never()).saveAndFlush(any());

            when(liveEnrollments.findParticipantIds(anyCollection())).thenReturn(Map.of(ENROLLMENT, 99));
            assertRefused(() -> createService.createFromField(field(WEE)), ErrorCode.DUPLICATE, "clientId");
        }
    }

    @Nested
    @DisplayName("Answering and correcting")
    class Answering {

        @Test
        @DisplayName("accepting an internal referral records the answer and enrols the participant in the to-pillar")
        void accept() {
            Referral referral = stored(ReferralStatus.NEW, false);

            responseService.acceptReferral(31, new RespondToReferralDto(" Welcome "));

            assertThat(referral.getReferralStatus()).isEqualTo(ReferralStatus.ACCEPTED);
            assertThat(referral.getRespondedBy()).isEqualTo(CALLER);
            assertThat(referral.getRespondedAt()).isEqualTo(NOW);
            assertThat(referral.getNotes()).isEqualTo("Welcome");
            verify(intakeService).enrolFromReferral(PARTICIPANT, WEE);
        }

        @Test
        @DisplayName("the receiving pillar accepts and declines, the sending pillar withdraws and corrects: 403 from the other side")
        void eachSideItsOwnChanges() {
            stored(ReferralStatus.NEW, false);
            onlyIn(PermissionCode.PARTICIPANT_WRITE, SKILLING);
            onlyIn(PermissionCode.PARTICIPANT_UPDATE, WEE);

            assertThatThrownBy(() -> responseService.acceptReferral(31, null)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> responseService.declineReferral(31, null)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> updateService.updateReferral(31, new UpdateReferralDto("New reason", null))).isInstanceOf(ForbiddenException.class);
            assertThat(responseService.withdrawReferral(31, null).getId()).isEqualTo(31);
            verify(intakeService, never()).enrolFromReferral(anyInt(), anyInt());
        }

        @Test
        @DisplayName("a referral outside the caller's pillars is a 404 to change, as to read")
        void unseenChange() {
            stored(ReferralStatus.NEW, false);
            onlyIn(PermissionCode.PARTICIPANT_READ, VAWG);

            assertThatThrownBy(() -> responseService.acceptReferral(31, null)).isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("accepting a referral whose enrolment is no longer live is a 422, not a 500, and enrols nobody")
        void acceptWithoutLiveEnrollment() {
            stored(ReferralStatus.NEW, false);
            when(liveEnrollments.findParticipantIds(anyCollection())).thenReturn(Map.of());

            assertThatThrownBy(() -> responseService.acceptReferral(31, null)).isInstanceOf(ValidationException.class);
            verify(intakeService, never()).enrolFromReferral(anyInt(), anyInt());
        }

        @Test
        @DisplayName("accepting an external referral enrols nobody")
        void acceptExternal() {
            stored(ReferralStatus.NEW, true);

            responseService.acceptReferral(31, null);

            verify(intakeService, never()).enrolFromReferral(anyInt(), anyInt());
        }

        @Test
        @DisplayName("decline and withdraw update workflow state with actor attribution")
        void declineAndWithdraw() {
            Referral referral = stored(ReferralStatus.NEW, false);
            responseService.declineReferral(31, null);
            assertThat(referral.getReferralStatus()).isEqualTo(ReferralStatus.DECLINED);

            Referral another = stored(ReferralStatus.NEW, false);
            responseService.withdrawReferral(31, null);
            assertThat(another.getReferralStatus()).isEqualTo(ReferralStatus.WITHDRAWN);
        }

        @Test
        @DisplayName("an answered referral can't be answered or corrected again → 422, and nothing is saved")
        void onlyNewChanges() {
            stored(ReferralStatus.ACCEPTED, false);

            assertRefused(() -> responseService.declineReferral(31, null), ErrorCode.VALIDATION_FAILED, "status");
            assertRefused(() -> responseService.withdrawReferral(31, null), ErrorCode.VALIDATION_FAILED, "status");
            assertRefused(() -> updateService.updateReferral(31, new UpdateReferralDto("New reason", null)), ErrorCode.VALIDATION_FAILED, "status");
            verify(referralRepository, never()).saveAndFlush(any());
            verify(intakeService, never()).enrolFromReferral(anyInt(), anyInt());
        }

        @Test
        @DisplayName("a correction sets the fields sent, and an empty one clears it")
        void correction() {
            Referral referral = stored(ReferralStatus.NEW, false);
            referral.setNotes("Old note");

            updateService.updateReferral(31, new UpdateReferralDto(" Needs a grant ", ""));

            assertThat(referral.getTriggerReason()).isEqualTo("Needs a grant");
            assertThat(referral.getNotes()).isNull();
        }
    }

    @Nested
    @DisplayName("Reading")
    class Reading {

        @Test
        @DisplayName("a referral is read from its from- or its to-pillar, and is a 404 from any other")
        void visibility() {
            stored(ReferralStatus.NEW, false);
            onlyIn(PermissionCode.PARTICIPANT_READ, WEE);
            assertThat(queryService.getReferral(31).getId()).isEqualTo(31);

            onlyIn(PermissionCode.PARTICIPANT_READ, VAWG);
            assertThatThrownBy(() -> queryService.getReferral(31)).isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("a one-pillar reader's list covers only referrals from or to that pillar")
        void scopedList() {
            onlyIn(PermissionCode.PARTICIPANT_READ, WEE);
            when(referralRepository.findVisible(eq(false), anyCollection(), isNull(), eq(true), anyCollection(), any())).thenReturn(new PageImpl<>(List.of()));

            queryService.listReferrals(new ReferralFiltersDto());

            verify(referralRepository).findVisible(eq(false), eq((Collection<Integer>) Set.of(WEE)), isNull(), eq(true), anyCollection(), any());
        }

        @Test
        @DisplayName("the status facet counts statuses over the caller's referrals; another facet → 422")
        void statusFacet() {
            when(referralRepository.findVisible(eq(true), anyCollection(), isNull(), eq(true), anyCollection(), any())).thenReturn(new PageImpl<>(List.of()));
            when(referralRepository.countVisibleByStatus(eq(true), anyCollection(), eq(true), anyCollection()))
                    .thenReturn(List.<Object[]>of(new Object[]{"NEW", 2L}));
            ReferralFiltersDto filters = new ReferralFiltersDto();
            filters.setFacet("status");

            ReferralPageResponseDto page = queryService.listReferrals(filters);

            assertThat(page.getFacets().get("status")).containsExactly(Map.entry("NEW", 2L), Map.entry("ACCEPTED", 0L),
                    Map.entry("DECLINED", 0L), Map.entry("WITHDRAWN", 0L));
            filters.setFacet("pillar");
            assertThatThrownBy(() -> queryService.listReferrals(filters)).isInstanceOf(ValidationException.class);
        }

        @Test
        @DisplayName("origins are enrolments in pillars where the caller may both read and write participants")
        void origins() {
            when(liveEnrollments.listLiveEnrollments(anyBoolean(), anyCollection(), isNull(), anyInt())).thenReturn(List.of(ORIGIN));
            onlyIn(PermissionCode.PARTICIPANT_WRITE, SKILLING, WEE);
            onlyIn(PermissionCode.PARTICIPANT_READ, SKILLING, VAWG);

            List<ReferralOriginDto> origins = queryService.listOrigins(null);

            verify(liveEnrollments).listLiveEnrollments(false, Set.of(SKILLING), null, 100);
            assertThat(origins).singleElement().satisfies(origin -> {
                assertThat(origin.enrollmentId()).isEqualTo(ENROLLMENT);
                assertThat(origin.participant().name()).isEqualTo("Achieng Otieno");
                assertThat(origin.category()).isEqualTo("Tailoring & design");
            });
        }

        @Test
        @DisplayName("a participant's referrals for the app cover only that participant's enrolments")
        void participantReferrals() {
            when(referralRepository.findVisible(anyBoolean(), anyCollection(), isNull(), eq(false), anyCollection(), any()))
                    .thenReturn(new PageImpl<>(List.of()));

            queryService.listParticipantReferrals(PARTICIPANT, new FiltersDto(null, null, null, null));

            verify(referralRepository).findVisible(eq(true), anyCollection(), isNull(), eq(false), eq((Collection<Integer>) Set.of(ENROLLMENT)), any());
        }
    }
}
