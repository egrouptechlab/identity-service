package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.platform.documents.dto.AddDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentReviewRequestDto;
import com.egroup.creawmerl.platform.documents.mapper.PortalDocumentMapper;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.documents.service.DocumentReviewService;
import com.egroup.creawmerl.platform.enrolment.dto.CaseloadFiltersDto;
import com.egroup.creawmerl.platform.enrolment.dto.CreateEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.CreatePillarEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentAnswersDto;
import com.egroup.creawmerl.platform.enrolment.dto.CreateStageEventDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentResultDto;
import com.egroup.creawmerl.platform.enrolment.dto.FieldSubmissionFiltersDto;
import com.egroup.creawmerl.platform.enrolment.dto.FieldSubmissionPageResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentFiltersDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentPageResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.ReviewFieldSubmissionDto;
import com.egroup.creawmerl.platform.enrolment.mapper.EnrollmentMapper;
import com.egroup.creawmerl.platform.enrolment.mapper.ParticipantStageEventMapper;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import com.egroup.creawmerl.platform.enrolment.model.StageEventType;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.enrolment.repository.ParticipantStageEventRepository;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.participants.service.participant.ParticipantFieldService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.PipelineStagesResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.shared.config.ConfigListItem;
import com.egroup.creawmerl.shared.config.ReferenceProperties;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Enrolment services: enrolling, the stage engine, reads and field-submission review")
class EnrollmentServicesTest {

    private static final int VAWG = 1;
    private static final int WEE = 2;
    private static final int WROS = 5;
    private static final int PARTICIPANT = 7;
    private static final int CALLER = 4;
    private static final int OTHER_USER = 9;
    private static final Instant NOW = Instant.parse("2026-10-28T09:00:00Z");
    private static final Instant ENROLLED = Instant.parse("2026-10-04T13:30:00Z");
    private static final UUID CLIENT_ID = UUID.fromString("0d8e5b8a-3b2d-4c55-9a7e-2d1f0b9c4e11");

    /** VAWG's field pipeline: RISK_ASSESSMENT and SERVICE_REFERRAL may be skipped. */
    private static final StageResponseDto INTAKE = new StageResponseDto(46, "INTAKE", "Intake", 1, false);
    private static final StageResponseDto RISK = new StageResponseDto(47, "RISK_ASSESSMENT", "Risk assessment", 2, true);
    private static final StageResponseDto REFERRAL = new StageResponseDto(48, "SERVICE_REFERRAL", "Service referral", 3, true);
    private static final StageResponseDto SUPPORT_PLAN = new StageResponseDto(49, "SUPPORT_PLAN", "Support plan", 4, false);
    private static final StageResponseDto CASE_CLOSED = new StageResponseDto(50, "CASE_CLOSED", "Case closed", 5, true);
    private static final List<StageResponseDto> VAWG_STAGES = List.of(INTAKE, RISK, REFERRAL, SUPPORT_PLAN, CASE_CLOSED);

    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private ParticipantStageEventRepository eventRepository;
    @Mock
    private PipelineService pipelineService;
    @Mock
    private PillarService pillarService;
    @Mock
    private ReferenceProperties referenceProperties;
    @Mock
    private ParticipantFieldService participantFieldService;
    @Mock
    private ParticipantDirectoryService participantDirectory;
    @Mock
    private DocumentQueryService documentQueryService;
    @Mock
    private DocumentCaptureService documentCaptureService;
    @Mock
    private DocumentReviewService documentReviewService;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private PillarEnrollmentExtension vawgExtension;
    @Mock
    private PermissionEvaluator permissionEvaluator;

    /** The events saved so far, as the repository would return them. */
    private final List<ParticipantStageEvent> events = new ArrayList<>();

    private StageEngine stageEngine;
    private EnrollmentIntakeService intakeService;
    private StageEventService stageEventService;
    private EnrollmentFieldQueryService fieldQueryService;
    private FieldSubmissionQueryService submissionQueryService;
    private FieldSubmissionReviewService reviewService;
    private FieldSubmissionDocumentService submissionDocumentService;
    private LiveEnrollmentService liveEnrollmentService;
    private PillarEnrollmentQueryService pillarQueryService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        when(vawgExtension.pillarCode()).thenReturn("VAWG");
        ObjectProvider<PillarEnrollmentExtension> provider = mock(ObjectProvider.class);
        when(provider.orderedStream()).thenAnswer(call -> Stream.of(vawgExtension));
        PillarEnrollmentExtensions extensions = new PillarEnrollmentExtensions(provider, pillarService);
        EnrollmentAccess access = new EnrollmentAccess(pillarService, permissionEvaluator);
        EnrollmentMapper enrollmentMapper = new EnrollmentMapper();
        ParticipantStageEventMapper eventMapper = new ParticipantStageEventMapper();

        stageEngine = new StageEngine(enrollmentRepository, eventRepository, pipelineService, pillarService, extensions, eventMapper, referenceProperties);
        fieldQueryService = new EnrollmentFieldQueryService(enrollmentRepository, eventRepository, stageEngine, extensions, access, participantFieldService,
                participantDirectory, pipelineService, documentQueryService, userDirectoryService, enrollmentMapper, eventMapper);
        pillarQueryService = new PillarEnrollmentQueryService(enrollmentRepository, eventRepository, access,
                participantDirectory, pipelineService, extensions, enrollmentMapper);
        intakeService = new EnrollmentIntakeService(enrollmentRepository, stageEngine, extensions, access, fieldQueryService, pillarQueryService,
                participantDirectory, pillarService, documentCaptureService, enrollmentMapper, Clock.fixed(NOW, ZoneOffset.UTC));
        stageEventService = new StageEventService(enrollmentRepository, eventRepository, stageEngine, access, fieldQueryService);
        submissionQueryService = new FieldSubmissionQueryService(eventRepository, enrollmentRepository, access,
                participantDirectory, pillarService, pipelineService, userDirectoryService, eventMapper);
        reviewService = new FieldSubmissionReviewService(eventRepository, access, submissionQueryService);
        submissionDocumentService = new FieldSubmissionDocumentService(submissionQueryService, access, documentCaptureService,
                documentQueryService, documentReviewService, new PortalDocumentMapper());
        liveEnrollmentService = new LiveEnrollmentService(enrollmentRepository, pipelineService, enrollmentMapper);

        SignedInUser.signIn(CALLER);
        when(permissionEvaluator.holds(any(), anyInt())).thenReturn(true);
        when(permissionEvaluator.findPillarsWith(any())).thenReturn(PillarScope.ALL);
        when(pillarService.findCodesById()).thenReturn(Map.of(VAWG, "VAWG", WEE, "WEE", WROS, "WROS"));
        when(pillarService.findNamesById()).thenReturn(Map.of(VAWG, "Violence Against Women & Girls"));
        when(pillarService.findActivePillarId("VAWG")).thenReturn(Optional.of(VAWG));
        when(pillarService.findActivePillarId("WEE")).thenReturn(Optional.of(WEE));
        when(pillarService.findActivePillarId("WROS")).thenReturn(Optional.of(WROS));
        when(pillarService.isActive(anyInt())).thenReturn(true);
        when(referenceProperties.lists()).thenReturn(Map.of("STAGE_CLOSE_OUTCOME", List.of(
                new ConfigListItem("GOALS_MET", "Goals met", 1, true, null),
                new ConfigListItem("REFERRED_TO_ANOTHER_SERVICE", "Referred to another service", 2, true, null),
                new ConfigListItem("SURVIVOR_WITHDREW", "Survivor withdrew", 3, true, null),
                new ConfigListItem("LOST_TO_FOLLOW_UP", "Lost to follow-up", 4, true, null))));
        when(pipelineService.findActivePipeline(VAWG)).thenReturn(Optional.of(new PipelineStagesResponseDto(9, "VAWG pathway", VAWG, 2, VAWG_STAGES)));
        when(pipelineService.findActivePipeline(WEE)).thenReturn(Optional.empty());
        when(pipelineService.findActivePipeline(WROS)).thenReturn(Optional.empty());
        when(pipelineService.findStages(anyCollection())).thenReturn(Map.of());
        when(participantDirectory.isLiveParticipant(PARTICIPANT)).thenReturn(true);
        when(participantFieldService.findSummaries(anyCollection())).thenReturn(Map.of());
        when(documentQueryService.listRequiredDocumentStatus(anyInt(), anyInt())).thenReturn(List.of());
        when(vawgExtension.findOpenServicePaths(anyInt())).thenReturn(List.of());
        when(vawgExtension.findProgress(anyInt())).thenReturn(List.of());
        when(enrollmentRepository.findByClientId(anyString())).thenReturn(Optional.empty());
        when(enrollmentRepository.findByParticipantIdAndPillarId(anyInt(), anyInt())).thenReturn(Optional.empty());
        when(enrollmentRepository.saveAndFlush(any(Enrollment.class))).thenAnswer(call -> {
            Enrollment saved = call.getArgument(0);
            if (saved.getId() == null) saved.setId(12);
            return saved;
        });
        when(eventRepository.findByLocalRef(anyString())).thenReturn(Optional.empty());
        when(eventRepository.save(any(ParticipantStageEvent.class))).thenAnswer(call -> {
            ParticipantStageEvent saved = call.getArgument(0);
            saved.setId(100 + events.size());
            events.add(saved);
            return saved;
        });
        when(eventRepository.findByEnrollmentIdAndDeletedFalseOrderByEventDateAscIdAsc(anyInt())).thenAnswer(call -> List.copyOf(events));
    }

    /** A saved VAWG enrolment of {@link #PARTICIPANT} on {@code stage}. */
    private Enrollment vawgEnrollmentAt(final StageResponseDto stage) {
        Enrollment enrollment = new Enrollment();
        enrollment.setId(12);
        enrollment.setParticipantId(PARTICIPANT);
        enrollment.setPillarId(VAWG);
        enrollment.setEntryCategory("Intake");
        enrollment.setEnrollmentStatus(EnrollmentStatus.OPEN);
        enrollment.setCurrentStageId(stage == null ? null : stage.id());
        enrollment.setEnrolledAt(ENROLLED);
        enrollment.setLastActivityAt(ENROLLED);
        when(enrollmentRepository.findByParticipantIdAndPillarIdAndDeletedFalse(PARTICIPANT, VAWG)).thenReturn(Optional.of(enrollment));
        when(enrollmentRepository.findById(12)).thenReturn(Optional.of(enrollment));
        return enrollment;
    }

    /** An event already in the enrolment's history. */
    private void happened(final StageEventType type, final StageResponseDto stage) {
        ParticipantStageEvent event = new ParticipantStageEvent();
        event.setId(50 + events.size());
        event.setEnrollmentId(12);
        event.setEventType(type);
        event.setStageDefinitionId(stage.id());
        event.setEventDate(ENROLLED);
        events.add(event);
    }

    private static CreateEnrollmentDto fieldEnrol(final int pillarId) {
        return CreateEnrollmentDto.builder().clientId(CLIENT_ID).pillarId(pillarId)
                .answers(pillarId == VAWG
                        ? EnrollmentAnswersDto.builder().violenceTypes(List.of("PHYSICAL")).servicePaths(List.of("COUNSELLING")).build()
                        : EnrollmentAnswersDto.builder().referralSource("SELF").build())
                .documents(List.of()).enrolledAt(ENROLLED).build();
    }

    private static CreateStageEventDto stageEvent(final StageEventType type, final String stageCode) {
        return CreateStageEventDto.builder().clientId(UUID.randomUUID()).type(type).stageCode(stageCode).occurredAt(NOW).build();
    }

    private static CreateStageEventDto closeSupportPlan() {
        return CreateStageEventDto.builder().clientId(UUID.randomUUID()).type(StageEventType.CLOSE_STAGE)
                .stageCode("SUPPORT_PLAN").outcomeCode("GOALS_MET").occurredAt(NOW).build();
    }

    private EnrollmentResultDto send(final CreateStageEventDto dto) {
        return stageEventService.recordStageEvent(PARTICIPANT, "VAWG", dto);
    }

    private static void assertRefused(final Runnable call, final ErrorCode errorCode) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }

    @Nested
    @DisplayName("Enrolling")
    class Enrolling {

        @Test
        @DisplayName("from the app: the row on step 1 with the pillar's first status, the step-1 ADVANCE with the clientId, the documents and VAWG's part")
        void fieldEnrolment() {
            EnrollmentResultDto result = intakeService.enrolFromField(PARTICIPANT, fieldEnrol(VAWG));

            ArgumentCaptor<Enrollment> saved = ArgumentCaptor.forClass(Enrollment.class);
            verify(enrollmentRepository).saveAndFlush(saved.capture());
            Enrollment enrollment = saved.getValue();
            assertThat(enrollment.getEntryCategory()).isEqualTo("Intake");
            assertThat(enrollment.getEnrollmentStatus()).isEqualTo(EnrollmentStatus.OPEN);
            assertThat(enrollment.getCurrentStageId()).isEqualTo(INTAKE.id());
            assertThat(enrollment.getEnrolledBy()).isEqualTo(CALLER);
            assertThat(enrollment.getLastActivityAt()).isEqualTo(ENROLLED);
            assertThat(enrollment.getClientId()).isEqualTo(CLIENT_ID.toString());
            assertThat(enrollment.getAnswers()).isEqualTo(Map.of(
                    "violenceTypes", List.of("PHYSICAL"), "servicePaths", List.of("COUNSELLING")));

            assertThat(events).singleElement().satisfies(event -> {
                assertThat(event.getEventType()).isEqualTo(StageEventType.ADVANCE);
                assertThat(event.getStageDefinitionId()).isEqualTo(INTAKE.id());
                assertThat(event.getLocalRef()).isEqualTo(CLIENT_ID.toString());
                assertThat(event.getSourceChannel()).isEqualTo(SourceChannel.MOBILE);
                assertThat(event.getStageEventStatus()).isEqualTo(StageEventStatus.RECORDED);
                assertThat(event.getEventDate()).isEqualTo(ENROLLED);
            });
            verify(documentCaptureService).attachFieldDocuments(new DocumentOwnerDto(DocumentOwnerType.PARTICIPANT, PARTICIPANT, PARTICIPANT),
                    "ENROLMENT", VAWG, List.of());
            verify(vawgExtension).onEnrolled(eq(12), eq(enrollment.getAnswers()), eq(ENROLLED));
            assertThat(result.created()).isTrue();
            assertThat(result.enrollment().getStageCode()).isEqualTo("INTAKE");
        }

        @Test
        @DisplayName("enrolling in a pillar the caller can't write participants for → 403, and nothing is saved")
        void otherPillar() {
            when(permissionEvaluator.holds(PermissionCode.PARTICIPANT_WRITE, VAWG)).thenReturn(false);

            assertThatThrownBy(() -> intakeService.enrolFromField(PARTICIPANT, fieldEnrol(VAWG))).isInstanceOf(ForbiddenException.class);
            verify(enrollmentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("a second enrolment in the same pillar → 422 ALREADY_ENROLLED, and nothing is saved")
        void alreadyEnrolled() {
            when(enrollmentRepository.findByParticipantIdAndPillarId(PARTICIPANT, VAWG)).thenReturn(Optional.of(new Enrollment()));

            assertRefused(() -> intakeService.enrolFromField(PARTICIPANT, fieldEnrol(VAWG)), ErrorCode.ALREADY_ENROLLED);
            verify(enrollmentRepository, never()).saveAndFlush(any());
            assertThat(events).isEmpty();
        }

        @Test
        @DisplayName("a replayed clientId returns the same enrolment as not new, and changes nothing")
        void replay() {
            Enrollment earlier = vawgEnrollmentAt(INTAKE);
            earlier.setClientId(CLIENT_ID.toString());
            when(enrollmentRepository.findByClientId(CLIENT_ID.toString())).thenReturn(Optional.of(earlier));

            EnrollmentResultDto result = intakeService.enrolFromField(PARTICIPANT, fieldEnrol(VAWG));

            assertThat(result.created()).isFalse();
            assertThat(result.enrollment().getId()).isEqualTo(12);
            verify(enrollmentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("an unknown participant → 404; a live participant can be enrolled regardless of pillar permission scope")
        void participantAndPermission() {
            assertThatThrownBy(() -> intakeService.enrolFromField(99, fieldEnrol(VAWG))).isInstanceOf(NotFoundException.class);

            assertThat(intakeService.enrolFromField(PARTICIPANT, fieldEnrol(VAWG)).created()).isTrue();
            verify(enrollmentRepository).saveAndFlush(any());
        }

        @Test
        @DisplayName("a pillar without a field pipeline or first status: no stage, no event, no status")
        void pillarWithoutPipeline() {
            intakeService.enrolFromField(PARTICIPANT, fieldEnrol(WEE));

            ArgumentCaptor<Enrollment> saved = ArgumentCaptor.forClass(Enrollment.class);
            verify(enrollmentRepository).saveAndFlush(saved.capture());
            assertThat(saved.getValue().getEnrollmentStatus()).isEqualTo(EnrollmentStatus.PENDING);
            assertThat(saved.getValue().getCurrentStageId()).isNull();
            assertThat(saved.getValue().getAnswers()).isEqualTo(Map.of("referralSource", "SELF"));
            assertThat(events).isEmpty();
        }

        @Test
        void vawgDetailsCannotBeStoredUnderAnotherPillarFromEitherChannel() {
            for (EnrollmentAnswersDto answers : List.of(
                    EnrollmentAnswersDto.builder().violenceTypes(List.of("PHYSICAL")).build(),
                    EnrollmentAnswersDto.builder().servicePaths(List.of("LEGAL")).build())) {
                var field = CreateEnrollmentDto.builder().clientId(CLIENT_ID).pillarId(WEE)
                        .answers(answers).enrolledAt(ENROLLED).build();
                var portal = CreatePillarEnrollmentDto.builder().participantId(PARTICIPANT)
                        .entryCategory("Intake").answers(answers).build();
                assertThatThrownBy(() -> intakeService.enrolFromField(PARTICIPANT, field))
                        .isInstanceOf(ValidationException.class);
                assertThatThrownBy(() -> intakeService.enrolInPillar("WEE", portal))
                        .isInstanceOf(ValidationException.class);
            }
            verify(enrollmentRepository, never()).saveAndFlush(any());
            assertThat(events).isEmpty();
        }

        @Test
        void portalUsesTheSameTypedAnswersAndVawgExtension() {
            var answers = EnrollmentAnswersDto.builder().referralSource("POLICE")
                    .violenceTypes(List.of("PHYSICAL")).servicePaths(List.of("COUNSELLING")).build();
            intakeService.enrolInPillar("VAWG", CreatePillarEnrollmentDto.builder()
                    .participantId(PARTICIPANT).entryCategory("Intake").answers(answers).build());
            ArgumentCaptor<Enrollment> saved = ArgumentCaptor.forClass(Enrollment.class);
            verify(enrollmentRepository).saveAndFlush(saved.capture());
            assertThat(saved.getValue().getAnswers()).isEqualTo(Map.of("referralSource", "POLICE",
                    "violenceTypes", List.of("PHYSICAL"), "servicePaths", List.of("COUNSELLING")));
            verify(vawgExtension).onEnrolled(eq(12), eq(saved.getValue().getAnswers()), eq(NOW));
        }

        @Test
        @DisplayName("portal register: a participant or an organisation, never both; a WRO enrolment has no status; the step-1 event is from the portal")
        void portalEnrolment() {
            assertThatThrownBy(() -> intakeService.enrolInPillar("WROS", CreatePillarEnrollmentDto.builder().participantId(PARTICIPANT)
                    .organisationId(3).entryCategory("Sub-grant applicant").build()))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("participantId"));
            when(participantDirectory.isLiveOrganisation(3)).thenReturn(true);
            when(participantDirectory.findOrganisationNames(anyCollection())).thenReturn(Map.of(3, "Sauti ya Mama"));

            PillarEnrollmentResponseDto created = intakeService.enrolInPillar("WROS", CreatePillarEnrollmentDto.builder()
                    .organisationId(3).entryCategory(" Sub-grant applicant ").build());

            assertThat(created.getRecordName()).isEqualTo("Sauti ya Mama");
            assertThat(created.getEntryCategory()).isEqualTo("Sub-grant applicant");
            assertThat(created.getEnrollmentStatus()).isNull();

            intakeService.enrolInPillar("VAWG", CreatePillarEnrollmentDto.builder().participantId(PARTICIPANT).entryCategory("Counselling").build());
            assertThat(events).singleElement().satisfies(event -> {
                assertThat(event.getSourceChannel()).isEqualTo(SourceChannel.PORTAL);
                assertThat(event.getLocalRef()).isNull();
            });
        }

        @Test
        @DisplayName("a register row carries the pillar module's own fields")
        void registerPillarFields() {
            when(vawgExtension.findRegisterFields(anyCollection())).thenAnswer(call -> {
                java.util.Collection<Integer> ids = call.getArgument(0);
                return Map.of(ids.iterator().next(), Map.of("counsellingCount", 2));
            });

            PillarEnrollmentResponseDto created = intakeService.enrolInPillar("VAWG", CreatePillarEnrollmentDto.builder()
                    .participantId(PARTICIPANT).entryCategory("Counselling").build());

            assertThat(created.getPillarFields()).containsEntry("counsellingCount", 2);
        }

        @Test
        @DisplayName("an organisation already enrolled in the pillar → 422 ALREADY_ENROLLED")
        void organisationAlreadyEnrolled() {
            when(participantDirectory.isLiveOrganisation(3)).thenReturn(true);
            when(enrollmentRepository.existsByOrganisationIdAndPillarIdAndDeletedFalse(3, WROS)).thenReturn(true);

            assertRefused(() -> intakeService.enrolInPillar("WROS", CreatePillarEnrollmentDto.builder()
                            .organisationId(3).entryCategory("Sub-grant applicant").build()),
                    ErrorCode.ALREADY_ENROLLED);
        }

        @Test
        @DisplayName("a portal registration's enrolment is an Intake recorded from the portal")
        void fromRegistration() {
            intakeService.enrolFromRegistration(PARTICIPANT, VAWG);

            ArgumentCaptor<Enrollment> saved = ArgumentCaptor.forClass(Enrollment.class);
            verify(enrollmentRepository).saveAndFlush(saved.capture());
            assertThat(saved.getValue().getEntryCategory()).isEqualTo("Intake");
            assertThat(saved.getValue().getEnrolledAt()).isEqualTo(NOW);
            assertThat(events).singleElement().satisfies(event -> assertThat(event.getSourceChannel()).isEqualTo(SourceChannel.PORTAL));
        }
    }

    @Nested
    @DisplayName("The stage engine")
    class Engine {

        @Test
        @DisplayName("SKIP of a stage that isn't optional → 422 STAGE_NOT_SKIPPABLE")
        void notSkippable() {
            vawgEnrollmentAt(INTAKE);

            assertRefused(() -> send(stageEvent(StageEventType.SKIP, "SUPPORT_PLAN")), ErrorCode.STAGE_NOT_SKIPPABLE);
            assertThat(events).isEmpty();
        }

        @Test
        @DisplayName("SKIP of the current stage moves on to the next stage that isn't skipped, and sets the activity date")
        void skipCurrent() {
            Enrollment enrollment = vawgEnrollmentAt(RISK);
            happened(StageEventType.SKIP, REFERRAL);

            EnrollmentResultDto result = send(stageEvent(StageEventType.SKIP, "RISK_ASSESSMENT"));

            assertThat(enrollment.getCurrentStageId()).isEqualTo(SUPPORT_PLAN.id());
            assertThat(enrollment.getLastActivityAt()).isEqualTo(NOW);
            assertThat(events.getLast().getEventType()).isEqualTo(StageEventType.SKIP);
            assertThat(events.getLast().getSourceChannel()).isEqualTo(SourceChannel.MOBILE);
            assertThat(result.created()).isTrue();
            assertThat(result.enrollment().getSkippedStageCodes()).containsExactly("RISK_ASSESSMENT", "SERVICE_REFERRAL");
        }

        @Test
        @DisplayName("SKIP of a stage already passed or skipped → 422")
        void skipPassedOrSkipped() {
            vawgEnrollmentAt(SUPPORT_PLAN);
            happened(StageEventType.SKIP, REFERRAL);

            assertRefused(() -> send(stageEvent(StageEventType.SKIP, "RISK_ASSESSMENT")), ErrorCode.VALIDATION_FAILED);
            assertRefused(() -> send(stageEvent(StageEventType.SKIP, "SERVICE_REFERRAL")), ErrorCode.VALIDATION_FAILED);
        }

        @Test
        @DisplayName("UNDO_SKIP of a skipped stage before the current one makes it current; of a stage not skipped → 422")
        void undoSkip() {
            Enrollment enrollment = vawgEnrollmentAt(SUPPORT_PLAN);
            happened(StageEventType.SKIP, REFERRAL);

            send(stageEvent(StageEventType.UNDO_SKIP, "SERVICE_REFERRAL"));

            assertThat(enrollment.getCurrentStageId()).isEqualTo(REFERRAL.id());
            assertRefused(() -> send(stageEvent(StageEventType.UNDO_SKIP, "RISK_ASSESSMENT")), ErrorCode.VALIDATION_FAILED);
        }

        @Test
        @DisplayName("ADD_PATH goes to VAWG's module and is recorded without a stage; a pillar without paths → 422")
        void addPath() {
            vawgEnrollmentAt(SUPPORT_PLAN);

            send(CreateStageEventDto.builder().clientId(UUID.randomUUID()).type(StageEventType.ADD_PATH).pathCode("LEGAL").occurredAt(NOW).build());

            verify(vawgExtension).addServicePath(12, "LEGAL", NOW);
            assertThat(events.getLast().getStageDefinitionId()).isNull();
            assertThat(events.getLast().getServicePathCode()).isEqualTo("LEGAL");

            Enrollment wee = vawgEnrollmentAt(INTAKE);
            wee.setPillarId(WEE);
            when(enrollmentRepository.findByParticipantIdAndPillarIdAndDeletedFalse(PARTICIPANT, WEE)).thenReturn(Optional.of(wee));
            assertThatThrownBy(() -> stageEventService.recordStageEvent(PARTICIPANT, "WEE", CreateStageEventDto.builder()
                    .clientId(UUID.randomUUID()).type(StageEventType.ADD_PATH).pathCode("LEGAL").occurredAt(NOW).build()))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getMessage()).isEqualTo(PillarEnrollmentExtension.NO_SERVICE_PATHS));
        }

        @Test
        @DisplayName("CLOSE_STAGE of the current stage tells the pillar's module and moves on; closing it again → 422")
        void closeStage() {
            Enrollment enrollment = vawgEnrollmentAt(SUPPORT_PLAN);
            send(closeSupportPlan());

            verify(vawgExtension).onStageClosed(12, "SUPPORT_PLAN", "GOALS_MET", NOW);
            assertThat(events.getLast().getOutcomeCode()).isEqualTo("GOALS_MET");
            assertThat(enrollment.getCurrentStageId()).isEqualTo(CASE_CLOSED.id());
            assertThat(enrollment.getEnrollmentStatus()).isEqualTo(EnrollmentStatus.CLOSED);
            assertRefused(() -> send(closeSupportPlan()), ErrorCode.VALIDATION_FAILED);
        }

        @Test
        @DisplayName("CLOSE_STAGE without an outcome → 422")
        void closeNeedsOutcome() {
            vawgEnrollmentAt(SUPPORT_PLAN);

            assertRefused(() -> send(stageEvent(StageEventType.CLOSE_STAGE, "SUPPORT_PLAN")), ErrorCode.VALIDATION_FAILED);
        }

        @Test
        @DisplayName("CLOSE_STAGE with an outcome not in STAGE_CLOSE_OUTCOME → 422, and nothing is saved")
        void closeNeedsKnownOutcome() {
            vawgEnrollmentAt(SUPPORT_PLAN);

            assertRefused(() -> send(CreateStageEventDto.builder().clientId(UUID.randomUUID()).type(StageEventType.CLOSE_STAGE)
                    .stageCode("SUPPORT_PLAN").outcomeCode("NOT_A_REAL_OUTCOME").occurredAt(NOW).build()), ErrorCode.VALIDATION_FAILED);
            assertThat(events).isEmpty();
        }

        @Test
        @DisplayName("skipping Case Closed before it's current still closes the enrolment once the prior stage closes")
        void skipCaseClosedEarly() {
            Enrollment enrollment = vawgEnrollmentAt(SUPPORT_PLAN);

            send(stageEvent(StageEventType.SKIP, "CASE_CLOSED"));
            assertThat(enrollment.getCurrentStageId()).isEqualTo(SUPPORT_PLAN.id());
            assertThat(enrollment.getEnrollmentStatus()).isEqualTo(EnrollmentStatus.OPEN);

            send(closeSupportPlan());

            assertThat(enrollment.getCurrentStageId()).isNull();
            assertThat(enrollment.getEnrollmentStatus()).isEqualTo(EnrollmentStatus.CLOSED);
        }

        @Test
        @DisplayName("a non-VAWG enrolment running out of stages isn't closed")
        void nonVawgRunningOutIsUnaffected() {
            StageResponseDto onlyStep = new StageResponseDto(60, "ONLY_STEP", "Only step", 1, true);
            when(pipelineService.findActivePipeline(WEE)).thenReturn(Optional.of(new PipelineStagesResponseDto(20, "WEE pathway", WEE, 1, List.of(onlyStep))));
            Enrollment enrollment = new Enrollment();
            enrollment.setId(77);
            enrollment.setParticipantId(PARTICIPANT);
            enrollment.setPillarId(WEE);
            enrollment.setEnrollmentStatus(EnrollmentStatus.OPEN);
            enrollment.setCurrentStageId(onlyStep.id());
            when(enrollmentRepository.findByParticipantIdAndPillarIdAndDeletedFalse(PARTICIPANT, WEE)).thenReturn(Optional.of(enrollment));

            stageEventService.recordStageEvent(PARTICIPANT, "WEE", stageEvent(StageEventType.SKIP, "ONLY_STEP"));

            assertThat(enrollment.getCurrentStageId()).isNull();
            assertThat(enrollment.getEnrollmentStatus()).isEqualTo(EnrollmentStatus.OPEN);
        }

        @Test
        @DisplayName("advanceTo moves only forward, passing over skipped stages, and VAWG closes on CASE_CLOSED")
        void advanceTo() {
            Enrollment enrollment = vawgEnrollmentAt(RISK);
            happened(StageEventType.SKIP, REFERRAL);

            stageEngine.advanceTo(12, "INTAKE", SourceChannel.PORTAL, NOW);
            assertThat(enrollment.getCurrentStageId()).isEqualTo(RISK.id());
            assertThat(events).hasSize(1);

            stageEngine.advanceTo(12, "SUPPORT_PLAN", SourceChannel.MOBILE, NOW);
            assertThat(enrollment.getCurrentStageId()).isEqualTo(SUPPORT_PLAN.id());
            assertThat(events.getLast().getEventType()).isEqualTo(StageEventType.ADVANCE);
            assertThat(enrollment.getEnrollmentStatus()).isEqualTo(EnrollmentStatus.OPEN);

            stageEngine.advanceTo(12, "CASE_CLOSED", SourceChannel.MOBILE, NOW);
            assertThat(enrollment.getEnrollmentStatus()).isEqualTo(EnrollmentStatus.CLOSED);
        }

        @Test
        @DisplayName("advanceTo to a stage the pipeline doesn't have is refused and moves nothing")
        void advanceToMissingStage() {
            Enrollment enrollment = vawgEnrollmentAt(RISK);

            assertThatThrownBy(() -> stageEngine.advanceTo(12, "NOT_IN_PIPELINE", SourceChannel.MOBILE, NOW))
                    .isInstanceOf(ValidationException.class);
            assertThat(enrollment.getCurrentStageId()).isEqualTo(RISK.id());
            assertThat(events).isEmpty();
        }

        @Test
        @DisplayName("the activity date never moves back")
        void activityNeverBack() {
            Enrollment enrollment = vawgEnrollmentAt(INTAKE);
            enrollment.setLastActivityAt(NOW);

            send(CreateStageEventDto.builder().clientId(UUID.randomUUID()).type(StageEventType.SKIP).stageCode("RISK_ASSESSMENT").occurredAt(ENROLLED).build());

            assertThat(enrollment.getLastActivityAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("a replayed clientId returns the enrolment as not new and records nothing; another enrolment's clientId → 422")
        void replay() {
            vawgEnrollmentAt(RISK);
            CreateStageEventDto skip = stageEvent(StageEventType.SKIP, "RISK_ASSESSMENT");
            ParticipantStageEvent earlier = new ParticipantStageEvent();
            earlier.setEnrollmentId(12);
            when(eventRepository.findByLocalRef(skip.getClientId().toString())).thenReturn(Optional.of(earlier));

            assertThat(send(skip).created()).isFalse();
            assertThat(events).isEmpty();

            earlier.setEnrollmentId(13);
            assertRefused(() -> send(skip), ErrorCode.DUPLICATE);
        }
    }

    @Nested
    @DisplayName("Reads")
    class Reads {

        @Test
        @DisplayName("an enrolment in any active pillar is readable after the pillar code is validated")
        void globalRead() {
            vawgEnrollmentAt(INTAKE);

            assertThat(fieldQueryService.getEnrollment(PARTICIPANT, "VAWG").getPillarId()).isEqualTo(VAWG);
        }

        @Test
        @DisplayName("an unknown pillar code → 404")
        void unknownPillar() {
            when(pillarService.findActivePillarId("NOPE")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> fieldQueryService.getEnrollment(PARTICIPANT, "NOPE")).isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("the caseload searches participants by name, and a search nobody matches lists nobody")
        void caseloadSearch() {
            when(participantDirectory.findParticipantIdsMatching("zawadi")).thenReturn(Set.of());
            when(enrollmentRepository.findCaseload(eq(VAWG), isNull(), eq(false), anyCollection(), any())).thenReturn(new PageImpl<>(List.of()));
            CaseloadFiltersDto filters = new CaseloadFiltersDto();
            filters.setSearch("zawadi");

            fieldQueryService.listCaseload("VAWG", filters);

            verify(enrollmentRepository).findCaseload(eq(VAWG), isNull(), eq(false), eq(Set.of(0)), any());
        }

        @Test
        @DisplayName("live enrollment lookups return the participant ids for the requested domain pillar")
        void liveEnrolments() {
            when(enrollmentRepository.findParticipantIdsLiveIn(VAWG)).thenReturn(Set.of(1, 2));

            assertThat(liveEnrollmentService.findParticipantsEnrolledIn(VAWG)).containsExactlyInAnyOrder(1, 2);
            assertThat(liveEnrollmentService.findLiveEnrolments(List.of())).isEmpty();
        }
    }

    @Nested
    @DisplayName("the pillar enrolment register")
    class Register {

        private void stubEmptyRegister() {
            when(enrollmentRepository.findRegister(anyInt(), any(), anyBoolean(), any(), any(), any(), any(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of()));
        }

        @Test
        @DisplayName("sort parses field:direction pairs and appends id as a tiebreaker; an unlisted field is 422")
        void sort() {
            PillarEnrollmentFiltersDto filters = new PillarEnrollmentFiltersDto();
            filters.setSort("enrolledAt:desc");

            Pageable pageable = filters.toPageable();

            assertThat(pageable.getSort()).containsExactly(Sort.Order.desc("enrolledAt"), Sort.Order.asc("id"));

            filters.setSort("participantName:asc");
            assertThatThrownBy(filters::toPageable)
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("sort"));
        }

        @Test
        @DisplayName("enrollmentStatus and currentStageCode narrow the register; an unknown stage code is 422")
        void statusAndStageFilter() {
            when(pipelineService.findStageByCode(9, "RISK_ASSESSMENT")).thenReturn(Optional.of(RISK));
            when(enrollmentRepository.findRegister(eq(VAWG), isNull(), eq(true), anyCollection(), anyCollection(),
                    eq(EnrollmentStatus.OPEN), eq(RISK.id()), eq(true), anyCollection(), any())).thenReturn(new PageImpl<>(List.of()));
            PillarEnrollmentFiltersDto filters = new PillarEnrollmentFiltersDto();
            filters.setEnrollmentStatus(EnrollmentStatus.OPEN);
            filters.setCurrentStageCode("RISK_ASSESSMENT");

            pillarQueryService.listEnrollments("VAWG", filters);

            verify(enrollmentRepository).findRegister(eq(VAWG), isNull(), eq(true), anyCollection(), anyCollection(),
                    eq(EnrollmentStatus.OPEN), eq(RISK.id()), eq(true), anyCollection(), any());

            filters.setCurrentStageCode("NOT_A_STAGE");
            assertThatThrownBy(() -> pillarQueryService.listEnrollments("VAWG", filters))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("currentStageCode"));
        }

        @Test
        @DisplayName("facet=enrollmentStatus returns every status with its count, zero included")
        void enrollmentStatusFacet() {
            stubEmptyRegister();
            when(enrollmentRepository.countByEnrollmentStatus(eq(VAWG), isNull(), eq(true), anyCollection(), anyCollection(),
                    isNull(), eq(true), anyCollection())).thenReturn(List.<Object[]>of(new Object[]{EnrollmentStatus.OPEN, 4L}));
            PillarEnrollmentFiltersDto filters = new PillarEnrollmentFiltersDto();
            filters.setFacet("enrollmentStatus");

            PillarEnrollmentPageResponseDto page = pillarQueryService.listEnrollments("VAWG", filters);

            assertThat(page.getFacets().get("enrollmentStatus")).containsEntry("OPEN", 4L).containsEntry("CLOSED", 0L);
        }

        @Test
        @DisplayName("facet=currentStageCode returns every pipeline stage's code with its count, zero included")
        void currentStageFacet() {
            stubEmptyRegister();
            when(enrollmentRepository.countByCurrentStage(eq(VAWG), isNull(), eq(true), anyCollection(), anyCollection(),
                    isNull(), eq(true), anyCollection())).thenReturn(List.<Object[]>of(new Object[]{RISK.id(), 3L}));
            PillarEnrollmentFiltersDto filters = new PillarEnrollmentFiltersDto();
            filters.setFacet("currentStageCode");

            PillarEnrollmentPageResponseDto page = pillarQueryService.listEnrollments("VAWG", filters);

            assertThat(page.getFacets().get("currentStageCode")).containsEntry("RISK_ASSESSMENT", 3L).containsEntry("INTAKE", 0L);
        }

        @Test
        @DisplayName("an unrecognised facet is 422")
        void unknownFacet() {
            stubEmptyRegister();
            PillarEnrollmentFiltersDto filters = new PillarEnrollmentFiltersDto();
            filters.setFacet("something-else");

            assertThatThrownBy(() -> pillarQueryService.listEnrollments("VAWG", filters))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("facet"));
        }

        @Test
        @DisplayName("latestRiskLevel resolves matching ids through the pillar extension and narrows the register")
        void riskLevelFilter() {
            when(vawgExtension.findEnrollmentIdsWithRiskLevel(Set.of("HIGH", "SEVERE"))).thenReturn(Set.of(5, 9));
            when(enrollmentRepository.findRegister(eq(VAWG), isNull(), eq(true), anyCollection(), anyCollection(), isNull(), isNull(),
                    eq(false), eq(Set.of(5, 9)), any())).thenReturn(new PageImpl<>(List.of()));
            PillarEnrollmentFiltersDto filters = new PillarEnrollmentFiltersDto();
            filters.setLatestRiskLevel("HIGH,SEVERE");

            pillarQueryService.listEnrollments("VAWG", filters);

            verify(enrollmentRepository).findRegister(eq(VAWG), isNull(), eq(true), anyCollection(), anyCollection(), isNull(), isNull(),
                    eq(false), eq(Set.of(5, 9)), any());
        }

        @Test
        @DisplayName("latestRiskLevel on a pillar without risk levels matches nothing, not a 422")
        void riskLevelOnNonVawgPillar() {
            when(enrollmentRepository.findRegister(eq(WEE), isNull(), eq(true), anyCollection(), anyCollection(), isNull(), isNull(),
                    eq(false), eq(Set.of(0)), any())).thenReturn(new PageImpl<>(List.of()));
            PillarEnrollmentFiltersDto filters = new PillarEnrollmentFiltersDto();
            filters.setLatestRiskLevel("HIGH");

            PillarEnrollmentPageResponseDto page = pillarQueryService.listEnrollments("WEE", filters);

            assertThat(page.getItems()).isEmpty();
        }

        @Test
        @DisplayName("a register row includes the participant's CREAW id")
        void creawId() {
            Enrollment enrollment = vawgEnrollmentAt(RISK);
            when(enrollmentRepository.findRegister(anyInt(), any(), anyBoolean(), any(), any(), any(), any(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(enrollment)));
            when(participantDirectory.findParticipantCreawIds(anyCollection())).thenReturn(Map.of(PARTICIPANT, "C-11011407"));

            PillarEnrollmentPageResponseDto page = pillarQueryService.listEnrollments("VAWG", new PillarEnrollmentFiltersDto());

            assertThat(page.getItems().getFirst().getParticipantCreawId()).isEqualTo("C-11011407");
        }
    }

    @Nested
    @DisplayName("Field submissions")
    class FieldSubmissions {

        private ParticipantStageEvent submission(final SourceChannel channel, final StageEventStatus status) {
            Enrollment enrollment = vawgEnrollmentAt(INTAKE);
            when(enrollmentRepository.findAllById(anyCollection())).thenReturn(List.of(enrollment));
            ParticipantStageEvent event = new ParticipantStageEvent();
            event.setId(31);
            event.setEnrollmentId(12);
            event.setEventType(StageEventType.ADVANCE);
            event.setSourceChannel(channel);
            event.setStageEventStatus(status);
            when(eventRepository.findById(31)).thenReturn(Optional.of(event));
            return event;
        }

        @Test
        @DisplayName("an all-pillar reader's list and status counts cover every pillar")
        void allPillarList() {
            when(eventRepository.findFieldSubmissions(any(), eq(true), anyCollection(), isNull(), isNull(), eq(true), anyCollection(), anyCollection(), any()))
                    .thenReturn(new PageImpl<>(List.of()));
            when(eventRepository.countFieldSubmissionsByStatus(any(), eq(true), anyCollection(), isNull(), eq(true), anyCollection(), anyCollection()))
                    .thenReturn(List.<Object[]>of(new Object[]{StageEventStatus.RECORDED, 3L}));
            FieldSubmissionFiltersDto filters = new FieldSubmissionFiltersDto();
            filters.setFacet("stageEventStatus");

            FieldSubmissionPageResponseDto page = submissionQueryService.listFieldSubmissions(filters);

            assertThat(page.getFacets().get("stageEventStatus")).containsExactly(Map.entry("RECORDED", 3L), Map.entry("VERIFIED", 0L), Map.entry("DISPUTED", 0L));
            verify(eventRepository).findFieldSubmissions(any(), eq(true), anyCollection(), isNull(), isNull(), eq(true), anyCollection(), anyCollection(), any());
            filters.setFacet("pillar");
            assertThatThrownBy(() -> submissionQueryService.listFieldSubmissions(filters)).isInstanceOf(ValidationException.class);
        }

        @Test
        @DisplayName("a one-pillar reader's list covers only that pillar's submissions")
        void scopedList() {
            when(permissionEvaluator.findPillarsWith(PermissionCode.PARTICIPANT_READ)).thenReturn(new PillarScope(false, Set.of(WEE)));
            when(eventRepository.findFieldSubmissions(any(), eq(false), anyCollection(), isNull(), isNull(), eq(true), anyCollection(), anyCollection(), any()))
                    .thenReturn(new PageImpl<>(List.of()));

            submissionQueryService.listFieldSubmissions(new FieldSubmissionFiltersDto());

            verify(eventRepository).findFieldSubmissions(any(), eq(false), eq((Collection<Integer>) Set.of(WEE)), isNull(), isNull(), eq(true), anyCollection(), anyCollection(), any());
        }

        @Test
        @DisplayName("search matching a participant narrows the list to that participant's submissions")
        void searchByParticipant() {
            when(participantDirectory.findParticipantIdsMatching("faith")).thenReturn(Set.of(9));
            when(participantDirectory.findOrganisationIdsMatching("faith")).thenReturn(Set.of());
            when(eventRepository.findFieldSubmissions(any(), eq(true), anyCollection(), isNull(), isNull(), eq(false), eq(Set.of(9)), eq(Set.of(0)), any()))
                    .thenReturn(new PageImpl<>(List.of()));
            FieldSubmissionFiltersDto filters = new FieldSubmissionFiltersDto();
            filters.setSearch("faith");

            submissionQueryService.listFieldSubmissions(filters);

            verify(eventRepository).findFieldSubmissions(any(), eq(true), anyCollection(), isNull(), isNull(), eq(false), eq(Set.of(9)), eq(Set.of(0)), any());
        }

        @Test
        @DisplayName("search matching an organisation narrows the list to that organisation's submissions")
        void searchByOrganisation() {
            when(participantDirectory.findParticipantIdsMatching("creaw")).thenReturn(Set.of());
            when(participantDirectory.findOrganisationIdsMatching("creaw")).thenReturn(Set.of(44));
            when(eventRepository.findFieldSubmissions(any(), eq(true), anyCollection(), isNull(), isNull(), eq(false), eq(Set.of(0)), eq(Set.of(44)), any()))
                    .thenReturn(new PageImpl<>(List.of()));
            FieldSubmissionFiltersDto filters = new FieldSubmissionFiltersDto();
            filters.setSearch("creaw");

            submissionQueryService.listFieldSubmissions(filters);

            verify(eventRepository).findFieldSubmissions(any(), eq(true), anyCollection(), isNull(), isNull(), eq(false), eq(Set.of(0)), eq(Set.of(44)), any());
        }

        @Test
        @DisplayName("search matching nobody returns an empty page without error")
        void searchMatchingNobody() {
            when(participantDirectory.findParticipantIdsMatching("nobody")).thenReturn(Set.of());
            when(participantDirectory.findOrganisationIdsMatching("nobody")).thenReturn(Set.of());
            when(eventRepository.findFieldSubmissions(any(), eq(true), anyCollection(), isNull(), isNull(), eq(false), eq(Set.of(0)), eq(Set.of(0)), any()))
                    .thenReturn(new PageImpl<>(List.of()));
            FieldSubmissionFiltersDto filters = new FieldSubmissionFiltersDto();
            filters.setSearch("nobody");

            FieldSubmissionPageResponseDto page = submissionQueryService.listFieldSubmissions(filters);

            assertThat(page.getItems()).isEmpty();
        }

        @Test
        @DisplayName("search also narrows the facet=stageEventStatus counts to the matching rows")
        void searchNarrowsFacetCounts() {
            when(participantDirectory.findParticipantIdsMatching("faith")).thenReturn(Set.of(9));
            when(participantDirectory.findOrganisationIdsMatching("faith")).thenReturn(Set.of());
            when(eventRepository.findFieldSubmissions(any(), eq(true), anyCollection(), isNull(), isNull(), eq(false), eq(Set.of(9)), eq(Set.of(0)), any()))
                    .thenReturn(new PageImpl<>(List.of()));
            when(eventRepository.countFieldSubmissionsByStatus(any(), eq(true), anyCollection(), isNull(), eq(false), eq(Set.of(9)), eq(Set.of(0))))
                    .thenReturn(List.<Object[]>of(new Object[]{StageEventStatus.RECORDED, 1L}));
            FieldSubmissionFiltersDto filters = new FieldSubmissionFiltersDto();
            filters.setSearch("faith");
            filters.setFacet("stageEventStatus");

            FieldSubmissionPageResponseDto page = submissionQueryService.listFieldSubmissions(filters);

            assertThat(page.getFacets().get("stageEventStatus")).containsExactly(Map.entry("RECORDED", 1L), Map.entry("VERIFIED", 0L), Map.entry("DISPUTED", 0L));
            verify(eventRepository).countFieldSubmissionsByStatus(any(), eq(true), anyCollection(), isNull(), eq(false), eq(Set.of(9)), eq(Set.of(0)));
        }

        @Test
        @DisplayName("reading or reviewing one submission needs the code for its enrolment's pillar, and a refused review saves nothing")
        void pillarOfTheSubmission() {
            submission(SourceChannel.MOBILE, StageEventStatus.RECORDED);
            doThrow(new NotFoundException(UserMessages.NOT_FOUND)).when(permissionEvaluator).require(PermissionCode.FIELD_SUBMISSION_REVIEW, VAWG);

            submissionQueryService.getFieldSubmission(31);
            verify(permissionEvaluator).require(PermissionCode.PARTICIPANT_READ, VAWG);
            assertThatThrownBy(() -> reviewService.reviewFieldSubmission(31, new ReviewFieldSubmissionDto(StageEventStatus.VERIFIED)))
                    .isInstanceOf(NotFoundException.class);
            verify(eventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("a reviewer marks a RECORDED submission VERIFIED")
        void review() {
            ParticipantStageEvent event = submission(SourceChannel.MOBILE, StageEventStatus.RECORDED);

            assertThat(reviewService.reviewFieldSubmission(31, new ReviewFieldSubmissionDto(StageEventStatus.VERIFIED)).getReviewStatus()).isEqualTo("Approved");
            assertThat(event.getStageEventStatus()).isEqualTo(StageEventStatus.VERIFIED);
        }

        @Test
        @DisplayName("nobody reviews a submission they recorded themselves → 403, and nothing is saved")
        void ownSubmission() {
            ParticipantStageEvent event = submission(SourceChannel.MOBILE, StageEventStatus.RECORDED);
            event.setRecordedBy(CALLER);

            assertThatThrownBy(() -> reviewService.reviewFieldSubmission(31, new ReviewFieldSubmissionDto(StageEventStatus.VERIFIED)))
                    .isInstanceOf(ForbiddenException.class);
            assertThat(event.getStageEventStatus()).isEqualTo(StageEventStatus.RECORDED);
            verify(eventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("a submission already reviewed, or a review back to RECORDED → 422")
        void reviewOnce() {
            submission(SourceChannel.MOBILE, StageEventStatus.DISPUTED);
            assertThatThrownBy(() -> reviewService.reviewFieldSubmission(31, new ReviewFieldSubmissionDto(StageEventStatus.VERIFIED)))
                    .isInstanceOf(ValidationException.class);

            submission(SourceChannel.MOBILE, StageEventStatus.RECORDED);
            assertThatThrownBy(() -> reviewService.reviewFieldSubmission(31, new ReviewFieldSubmissionDto(StageEventStatus.RECORDED)))
                    .isInstanceOf(ValidationException.class);
            verify(eventRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("an event captured on the portal isn't a field submission → 404")
        void portalEvent() {
            submission(SourceChannel.PORTAL, StageEventStatus.RECORDED);

            assertThatThrownBy(() -> submissionQueryService.getFieldSubmission(31)).isInstanceOf(NotFoundException.class);
        }

        private static final int DOCUMENT = 20;

        private DocumentResponseDto uploadedDocument(final int ownerId, final Integer capturedBy) {
            return DocumentResponseDto.builder().id(DOCUMENT).ownerType(DocumentOwnerType.PARTICIPANT_STAGE_EVENT).ownerId(ownerId)
                    .capturedBy(capturedBy).verificationStatus(VerificationStatus.UPLOADED).build();
        }

        @Test
        @DisplayName("uploading creates a document owned by the submission, with its participant")
        void uploadsDocument() {
            submission(SourceChannel.MOBILE, StageEventStatus.RECORDED);
            when(documentCaptureService.addDocument(any(), eq(VAWG), eq("P3_FORM"), eq("https://files/c.pdf")))
                    .thenReturn(uploadedDocument(31, CALLER));

            submissionDocumentService.addDocument(31, new AddDocumentRequestDto("P3_FORM", "https://files/c.pdf"));

            ArgumentCaptor<DocumentOwnerDto> owner = ArgumentCaptor.forClass(DocumentOwnerDto.class);
            verify(documentCaptureService).addDocument(owner.capture(), eq(VAWG), eq("P3_FORM"), eq("https://files/c.pdf"));
            assertThat(owner.getValue()).isEqualTo(new DocumentOwnerDto(DocumentOwnerType.PARTICIPANT_STAGE_EVENT, 31, PARTICIPANT));
        }

        @Test
        @DisplayName("downloading a submission's own document returns what the documents module gives back")
        void downloadsDocument() {
            submission(SourceChannel.MOBILE, StageEventStatus.RECORDED);
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploadedDocument(31, OTHER_USER));
            DocumentResponseDto downloaded = DocumentResponseDto.builder().id(DOCUMENT).ownerType(DocumentOwnerType.PARTICIPANT_STAGE_EVENT)
                    .ownerId(31).capturedBy(OTHER_USER).verificationStatus(VerificationStatus.UPLOADED).fileUrl("https://files/c.pdf").build();
            when(documentQueryService.downloadDocument(DOCUMENT, VAWG)).thenReturn(downloaded);

            assertThat(submissionDocumentService.downloadDocument(31, DOCUMENT).getFileUrl()).isEqualTo("https://files/c.pdf");
        }

        @Test
        @DisplayName("a document that belongs to a different submission is a 404, on download and on review")
        void crossSubmissionIsNotFound() {
            submission(SourceChannel.MOBILE, StageEventStatus.RECORDED);
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploadedDocument(999, OTHER_USER));

            assertThatThrownBy(() -> submissionDocumentService.downloadDocument(31, DOCUMENT)).isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> submissionDocumentService.reviewDocument(31, DOCUMENT, new DocumentReviewRequestDto(VerificationStatus.VERIFIED)))
                    .isInstanceOf(NotFoundException.class);
            verify(documentReviewService, never()).reviewDocument(anyInt(), anyInt(), any());
        }

        @Test
        @DisplayName("reviewing your own upload is refused; reviewing someone else's succeeds")
        void documentMakerIsNotChecker() {
            submission(SourceChannel.MOBILE, StageEventStatus.RECORDED);
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploadedDocument(31, CALLER));

            assertThatThrownBy(() -> submissionDocumentService.reviewDocument(31, DOCUMENT, new DocumentReviewRequestDto(VerificationStatus.VERIFIED)))
                    .isInstanceOf(ForbiddenException.class);
            verify(documentReviewService, never()).reviewDocument(anyInt(), anyInt(), any());

            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploadedDocument(31, OTHER_USER));
            DocumentReviewRequestDto review = new DocumentReviewRequestDto(VerificationStatus.VERIFIED);
            when(documentReviewService.reviewDocument(DOCUMENT, VAWG, review)).thenReturn(uploadedDocument(31, OTHER_USER));

            submissionDocumentService.reviewDocument(31, DOCUMENT, review);
            verify(documentReviewService).reviewDocument(DOCUMENT, VAWG, review);
        }

        @Test
        @DisplayName("a caller without the code for the submission's pillar is refused, on upload, download and review")
        void documentWrongPillarIsRefused() {
            submission(SourceChannel.MOBILE, StageEventStatus.RECORDED);
            doThrow(new NotFoundException(UserMessages.NOT_FOUND)).when(permissionEvaluator).require(PermissionCode.PARTICIPANT_WRITE, VAWG);
            doThrow(new NotFoundException(UserMessages.NOT_FOUND)).when(permissionEvaluator).require(PermissionCode.PARTICIPANT_READ, VAWG);
            doThrow(new NotFoundException(UserMessages.NOT_FOUND)).when(permissionEvaluator).require(PermissionCode.DOCUMENT_VERIFY, VAWG);

            assertThatThrownBy(() -> submissionDocumentService.addDocument(31, new AddDocumentRequestDto("P3_FORM", "https://files/c.pdf")))
                    .isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> submissionDocumentService.downloadDocument(31, DOCUMENT)).isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> submissionDocumentService.reviewDocument(31, DOCUMENT, new DocumentReviewRequestDto(VerificationStatus.VERIFIED)))
                    .isInstanceOf(NotFoundException.class);
        }
    }
}
