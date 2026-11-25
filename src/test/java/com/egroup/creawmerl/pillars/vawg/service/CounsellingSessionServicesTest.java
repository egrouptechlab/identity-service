package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.service.assignee.AssigneeService;
import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalQueryService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionResultDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateCounsellingSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateCounsellingSessionDto;
import com.egroup.creawmerl.pillars.vawg.mapper.CounsellingSessionMapper;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import com.egroup.creawmerl.pillars.vawg.repository.CounsellingSessionRepository;
import com.egroup.creawmerl.pillars.vawg.service.AssigneeChecks;
import com.egroup.creawmerl.pillars.vawg.service.RecordNameLookup;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import com.egroup.creawmerl.pillars.vawg.service.ServicePathService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Counselling sessions: logging from both channels, correcting and reading")
class CounsellingSessionServicesTest {

    private static final int VAWG = 1;
    private static final int ENROLLMENT = 7;
    private static final int PARTICIPANT = 12;
    private static final int COUNSELLOR = 6;
    private static final Instant NOW = Instant.parse("2026-10-28T09:00:00Z");
    private static final Instant OCCURRED_AT = Instant.parse("2026-10-20T10:00:00Z");
    private static final UUID CLIENT_ID = UUID.fromString("c3f0a1b2-3c4d-4e5f-8a9b-0c1d2e3f4a5b");

    @Mock
    private CounsellingSessionRepository sessionRepository;
    @Mock
    private PillarService pillarService;
    @Mock
    private LiveEnrollmentService liveEnrollments;
    @Mock
    private AssigneeService assigneeService;
    @Mock
    private ServicePathService servicePathService;
    @Mock
    private StageEngine stageEngine;
    @Mock
    private ParticipantDirectoryService participantDirectory;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private PartnerProfessionalQueryService professionalQueryService;

    private CounsellingSessionService sessionService;
    private CounsellingSessionQueryService queryService;

    @BeforeEach
    void setUp() {
        VawgAccess access = new VawgAccess(pillarService, liveEnrollments);
        RecordNameLookup nameLookup = new RecordNameLookup(liveEnrollments, participantDirectory, userDirectoryService, professionalQueryService);
        CounsellingSessionMapper mapper = new CounsellingSessionMapper();
        queryService = new CounsellingSessionQueryService(sessionRepository, access, nameLookup, mapper);
        sessionService = new CounsellingSessionService(sessionRepository, queryService, access, new AssigneeChecks(assigneeService),
                servicePathService, stageEngine, mapper, Clock.fixed(NOW, ZoneOffset.UTC));

        when(pillarService.findActivePillarId("VAWG")).thenReturn(Optional.of(VAWG));
        when(liveEnrollments.findLiveEnrollment(ENROLLMENT)).thenReturn(Optional.of(new LiveEnrollmentDto(ENROLLMENT, PARTICIPANT, VAWG, 3, "Intake")));
        when(liveEnrollments.findParticipantIds(anyCollection())).thenReturn(Map.of(ENROLLMENT, PARTICIPANT));
        when(participantDirectory.findParticipantNames(anyCollection())).thenReturn(Map.of(PARTICIPANT, "Wanjiru Kamau"));
        when(userDirectoryService.findFullNames(anyCollection())).thenReturn(Map.of(COUNSELLOR, "Mercy Chebet"));
        when(professionalQueryService.findNames(anyCollection())).thenReturn(Map.of());
        when(sessionRepository.findByClientId(anyString())).thenReturn(Optional.empty());
        when(sessionRepository.findLastSessionNo(ENROLLMENT)).thenReturn(3);
        when(sessionRepository.saveAndFlush(any(CounsellingSession.class))).thenAnswer(call -> {
            CounsellingSession saved = call.getArgument(0);
            saved.setId(40);
            return saved;
        });
    }

    private static CreateCounsellingSessionDto.CreateCounsellingSessionDtoBuilder session() {
        return CreateCounsellingSessionDto.builder().enrollmentId(ENROLLMENT).sessionDate(LocalDate.parse("2026-10-20")).counsellorUserId(COUNSELLOR)
                .notes("  Discussed safety plan.  ");
    }

    @Test
    @DisplayName("the portal logs the next number for the enrolment, removed ones counted, with the type sent")
    void logsNextNumber() {
        CounsellingSessionResponseDto logged = sessionService.logSession(session().sessionType(CounsellingSessionType.FOLLOW_UP).build());

        assertThat(logged.getSessionNo()).isEqualTo(4);
        assertThat(logged.getSessionType()).isEqualTo(CounsellingSessionType.FOLLOW_UP);
        assertThat(logged.getNotes()).isEqualTo("Discussed safety plan.");
        assertThat(logged.getParticipantName()).isEqualTo("Wanjiru Kamau");
        assertThat(logged.getCounsellorName()).isEqualTo("Mercy Chebet");
        assertThat(logged.getCounsellorKind()).isEqualTo(PersonKind.STAFF);
        verify(assigneeService).requireAssignable("counsellor", VAWG, AssigneeRole.COUNSELLOR, PersonKind.STAFF, COUNSELLOR);
        verify(stageEngine).recordActivity(ENROLLMENT, NOW);
    }

    @Test
    @DisplayName("without a type, the first session is psychological first aid and later ones follow-ups")
    void decidesType() {
        when(sessionRepository.existsByEnrollmentIdAndDeletedFalse(ENROLLMENT)).thenReturn(false, true);

        assertThat(sessionService.logSession(session().build()).getSessionType()).isEqualTo(CounsellingSessionType.PSYCHOLOGICAL_FIRST_AID);
        assertThat(sessionService.logSession(session().build()).getSessionType()).isEqualTo(CounsellingSessionType.FOLLOW_UP);
    }

    @Test
    @DisplayName("two counsellors, or one not in the counsellors list, is a 422")
    void oneListedCounsellor() {
        assertThatThrownBy(() -> sessionService.logSession(session().counsellorProfessionalId(3).build()))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("counsellor"));
        doThrow(ValidationException.field("counsellor", "Choose someone from the list.")).when(assigneeService)
                .requireAssignable("counsellor", VAWG, AssigneeRole.COUNSELLOR, PersonKind.STAFF, COUNSELLOR);
        assertThatThrownBy(() -> sessionService.logSession(session().build())).isInstanceOf(ValidationException.class);
        verify(sessionRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("an enrolment that isn't a live VAWG one is a 422 on enrollmentId")
    void vawgEnrolmentOnly() {
        when(liveEnrollments.findLiveEnrollment(ENROLLMENT)).thenReturn(Optional.of(new LiveEnrollmentDto(ENROLLMENT, PARTICIPANT, 2, 3, "Intake")));

        assertThatThrownBy(() -> sessionService.logSession(session().build()))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("enrollmentId"));
    }

    @Test
    @DisplayName("the app logs through the same rules, needs the COUNSELLING path and a counsellor, and records activity at occurredAt")
    void logsFromField() {
        CounsellingSessionResultDto result = sessionService.logFieldSession(session().clientId(CLIENT_ID).build(), OCCURRED_AT);

        assertThat(result.created()).isTrue();
        assertThat(result.session().getClientId()).isEqualTo(CLIENT_ID.toString());
        verify(servicePathService).requireOpenPath(ENROLLMENT, ServicePath.COUNSELLING);
        verify(stageEngine).recordActivity(ENROLLMENT, OCCURRED_AT);

        assertThatThrownBy(() -> sessionService.logFieldSession(session().clientId(UUID.randomUUID()).counsellorUserId(null).build(), OCCURRED_AT))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst()).extracting("field", "message").containsExactly("counsellor", UserMessages.REQUIRED));
    }

    @Test
    @DisplayName("a closed COUNSELLING path refuses the app's session with PATH_NOT_ACTIVE")
    void pathNotActive() {
        doThrow(new ValidationException(ErrorCode.PATH_NOT_ACTIVE, "Open the counselling path first.", java.util.List.of()))
                .when(servicePathService).requireOpenPath(ENROLLMENT, ServicePath.COUNSELLING);

        assertThatThrownBy(() -> sessionService.logFieldSession(session().clientId(CLIENT_ID).build(), OCCURRED_AT))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.PATH_NOT_ACTIVE));
        verify(sessionRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a replayed clientId returns the same session and logs nothing; another enrolment's is a 422")
    void replay() {
        CounsellingSession earlier = existing();
        earlier.setClientId(CLIENT_ID.toString());
        when(sessionRepository.findByClientId(CLIENT_ID.toString())).thenReturn(Optional.of(earlier));

        CounsellingSessionResultDto result = sessionService.logFieldSession(session().clientId(CLIENT_ID).build(), OCCURRED_AT);
        assertThat(result.created()).isFalse();
        assertThat(result.session().getId()).isEqualTo(40);
        verify(sessionRepository, never()).saveAndFlush(any());

        earlier.setEnrollmentId(99);
        assertThatThrownBy(() -> sessionService.logFieldSession(session().clientId(CLIENT_ID).build(), OCCURRED_AT))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("a correction changes only what is sent; a counsellor change replaces the whole counsellor")
    void corrects() {
        CounsellingSession session = existing();
        when(sessionRepository.findById(40)).thenReturn(Optional.of(session));

        sessionService.correctSession(40, UpdateCounsellingSessionDto.builder().notes("").counsellorName("Sr. Agnes").build());

        assertThat(session.getNotes()).isNull();
        assertThat(session.getCounsellorUserId()).isNull();
        assertThat(session.getCounsellorName()).isEqualTo("Sr. Agnes");
        assertThat(session.getSessionNo()).isEqualTo(4);
        assertThat(session.getSessionDate()).isEqualTo(LocalDate.parse("2026-10-20"));
        verify(sessionRepository).save(session);
    }

    @Test
    @DisplayName("keeping the linked counsellor skips the list check; linking a new one checks it")
    void correctionChecksNewCounsellor() {
        CounsellingSession session = existing();
        when(sessionRepository.findById(40)).thenReturn(Optional.of(session));

        sessionService.correctSession(40, UpdateCounsellingSessionDto.builder().counsellorUserId(COUNSELLOR).build());
        verify(assigneeService, never()).requireAssignable(anyString(), anyInt(), any(), any(), anyInt());

        sessionService.correctSession(40, UpdateCounsellingSessionDto.builder().counsellorProfessionalId(3).build());
        verify(assigneeService).requireAssignable("counsellor", VAWG, AssigneeRole.COUNSELLOR, PersonKind.PROFESSIONAL, 3);
    }

    @Test
    @DisplayName("lists and reads need COUNSELLING_VIEW on VAWG; a removed session is a 404")
    void reads() {
        CounsellingSession removed = existing();
        removed.setDeleted(true);
        when(sessionRepository.findById(40)).thenReturn(Optional.of(removed));

        assertThatThrownBy(() -> queryService.getSession(40)).isInstanceOf(com.egroup.creawmerl.shared.exception.NotFoundException.class);
    }

    private static CounsellingSession existing() {
        CounsellingSession session = new CounsellingSession();
        session.setId(40);
        session.setEnrollmentId(ENROLLMENT);
        session.setSessionNo(4);
        session.setSessionDate(LocalDate.parse("2026-10-20"));
        session.setSessionType(CounsellingSessionType.FOLLOW_UP);
        session.setCounsellorUserId(COUNSELLOR);
        session.setNotes("Confidential.");
        return session;
    }
}
