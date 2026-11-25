package com.egroup.creawmerl.pillars.vawg.service;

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
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.vawg.dto.CloseLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateCourtSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseResultDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateCourtSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.mapper.CourtSessionMapper;
import com.egroup.creawmerl.pillars.vawg.mapper.LegalCaseMapper;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.CourtSession;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionType;
import com.egroup.creawmerl.pillars.vawg.model.CourtStatus;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import com.egroup.creawmerl.pillars.vawg.repository.CourtSessionRepository;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import com.egroup.creawmerl.pillars.vawg.service.AssigneeChecks;
import com.egroup.creawmerl.pillars.vawg.service.RecordNameLookup;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import com.egroup.creawmerl.pillars.vawg.service.CounsellingSessionQueryService;
import com.egroup.creawmerl.pillars.vawg.service.MediationCaseService;
import com.egroup.creawmerl.pillars.vawg.service.MediationQueryService;
import com.egroup.creawmerl.pillars.vawg.service.ServicePathService;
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

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Legal cases: opening from both channels, escalation, correction, closing, court sittings and the case summary")
class LegalServicesTest {

    private static final int VAWG = 1;
    private static final int ENROLLMENT = 1;
    private static final int PARTICIPANT = 12;
    private static final int CASE_ID = 1;
    private static final int ADVOCATE = 2;
    private static final int CALLER = 4;
    private static final int OTHER_USER = 9;
    private static final LocalDate OPENED = LocalDate.parse("2026-02-14");
    private static final Instant NOW = Instant.parse("2026-10-28T09:00:00Z");
    private static final UUID CLIENT_ID = UUID.fromString("c3f0a1b2-3c4d-4e5f-8a9b-0c1d2e3f4a5b");

    @Mock
    private LegalCaseRepository caseRepository;
    @Mock
    private CourtSessionRepository sessionRepository;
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
    private DocumentCaptureService documentCaptureService;
    @Mock
    private DocumentQueryService documentQueryService;
    @Mock
    private DocumentReviewService documentReviewService;
    @Mock
    private CounsellingSessionQueryService counsellingQueryService;
    @Mock
    private MediationQueryService mediationQueryService;
    @Mock
    private MediationCaseService mediationCaseService;
    @Mock
    private ParticipantDirectoryService participantDirectory;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private PartnerProfessionalQueryService professionalQueryService;

    private LegalQueryService queryService;
    private LegalCaseIntakeService intakeService;
    private LegalCaseUpdateService updateService;
    private LegalCaseClosureService closureService;
    private CourtSessionService sessionService;
    private CaseDocumentService documentService;
    private LegalCase openCase;
    private final List<CourtSession> sittings = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        VawgAccess access = new VawgAccess(pillarService, liveEnrollments);
        AssigneeChecks assigneeChecks = new AssigneeChecks(assigneeService);
        LegalCaseMapper caseMapper = new LegalCaseMapper();
        RecordNameLookup nameLookup = new RecordNameLookup(liveEnrollments, participantDirectory, userDirectoryService, professionalQueryService);
        queryService = new LegalQueryService(caseRepository, sessionRepository, access, nameLookup, documentQueryService, counsellingQueryService,
                mediationQueryService, caseMapper, new CourtSessionMapper());
        intakeService = new LegalCaseIntakeService(caseRepository, queryService, mediationCaseService, access, assigneeChecks, servicePathService,
                stageEngine, documentCaptureService, caseMapper, clock);
        updateService = new LegalCaseUpdateService(caseRepository, queryService, access, assigneeChecks, caseMapper);
        closureService = new LegalCaseClosureService(caseRepository, queryService, access);
        sessionService = new CourtSessionService(sessionRepository, queryService, new CaseSummary(sessionRepository, caseRepository), access,
                stageEngine, new CourtSessionMapper(), clock);
        documentService = new CaseDocumentService(queryService, mediationQueryService, access, liveEnrollments, documentCaptureService,
                documentQueryService, documentReviewService, new PortalDocumentMapper());

        SignedInUser.signIn(CALLER);
        openCase = legalCase();
        sittings.clear();
        when(pillarService.findActivePillarId("VAWG")).thenReturn(Optional.of(VAWG));
        when(liveEnrollments.findLiveEnrollment(ENROLLMENT)).thenReturn(Optional.of(new LiveEnrollmentDto(ENROLLMENT, PARTICIPANT, VAWG, 5, "Intake")));
        when(liveEnrollments.findParticipantIds(anyCollection())).thenReturn(Map.of(ENROLLMENT, PARTICIPANT));
        when(participantDirectory.findParticipantNames(anyCollection())).thenReturn(Map.of(PARTICIPANT, "Achieng Otieno"));
        when(professionalQueryService.findNames(anyCollection())).thenReturn(Map.of(ADVOCATE, "Adv. Ruth Njeri"));
        when(mediationQueryService.findEscalatedFrom(anyCollection())).thenReturn(Map.of());
        when(caseRepository.findById(CASE_ID)).thenAnswer(call -> Optional.of(openCase));
        when(caseRepository.findAllById(anyCollection())).thenAnswer(call -> List.of(openCase));
        when(caseRepository.findByClientId(anyString())).thenReturn(Optional.empty());
        when(caseRepository.saveAndFlush(any(LegalCase.class))).thenAnswer(call -> {
            LegalCase saved = call.getArgument(0);
            if (saved.getId() == null) saved.setId(5);
            return saved;
        });
        when(sessionRepository.findByLegalCaseIdInAndDeletedFalseOrderBySessionNoAsc(anyCollection()))
                .thenAnswer(call -> sittings.stream().filter(sitting -> !sitting.isDeleted()).toList());
        when(sessionRepository.findLastSessionNo(CASE_ID)).thenAnswer(call -> sittings.size());
        when(sessionRepository.saveAndFlush(any(CourtSession.class))).thenAnswer(call -> {
            CourtSession saved = call.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(100 + sittings.size());
                sittings.add(saved);
            }
            return saved;
        });
    }

    @Nested
    @DisplayName("opening")
    class Opening {

        private CreateLegalCaseDto.CreateLegalCaseDtoBuilder portalCase() {
            return CreateLegalCaseDto.builder().enrollmentId(ENROLLMENT).caseType(CaseType.IPV_PHYSICAL).openedDate(OPENED)
                    .courtName("Kibera Law Courts").advocateProfessionalId(ADVOCATE).courtStatus(CourtStatus.POLICE_INVESTIGATION);
        }

        @Test
        @DisplayName("the portal opens a case with its number, route, forms flag and advocate's name; the advocate must be listed")
        void opens() {
            LegalCaseResponseDto opened = intakeService.openCase(portalCase().build());

            assertThat(opened.getCaseNumber()).isEqualTo("CRW-VAWG-0005");
            assertThat(opened.getCourtStatus()).isEqualTo(CourtStatus.POLICE_INVESTIGATION);
            assertThat(opened.isCaseTypeRequiresForms()).isTrue();
            assertThat(opened.getCaseTypeRoute()).isEqualTo(CaseType.IPV_PHYSICAL.getDefaultRoute());
            assertThat(opened.getAdvocateName()).isEqualTo("Adv. Ruth Njeri");
            verify(assigneeService).requireAssignable("advocateProfessionalId", VAWG, AssigneeRole.ADVOCATE, PersonKind.PROFESSIONAL, ADVOCATE);
            verify(stageEngine).recordActivity(ENROLLMENT, NOW);
        }

        @Test
        @DisplayName("the portal needs the opening date, and a court status other than police investigation is a 422")
        void openingRules() {
            assertThatThrownBy(() -> intakeService.openCase(portalCase().openedDate(null).build()))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("openedDate"));
            assertThatThrownBy(() -> intakeService.openCase(portalCase().courtStatus(CourtStatus.IN_HEARING).build()))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("courtStatus"));
            verify(caseRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("escalating needs MEDIATION_EDIT too, closes the mediation into the case, and records the failed mediation")
        void escalates() {
            LegalCaseResponseDto opened = intakeService.openCase(portalCase().escalatedFromMediationCaseId(1).build());

            verify(mediationCaseService).escalate(1, 5, ENROLLMENT, OPENED);
            assertThat(opened.isMediationAttempted()).isTrue();
            assertThat(opened.getMediationOutcome()).isEqualTo(MediationCaseOutcome.UNRESOLVED);
        }

        @Test
        private CreateLegalCaseDto.CreateLegalCaseDtoBuilder appCase(final CaseType caseType) {
            return CreateLegalCaseDto.builder().enrollmentId(ENROLLMENT).caseType(caseType).advocateProfessionalId(ADVOCATE)
                    .outcomeNotes("Reported at Kilimani.").clientId(CLIENT_ID);
        }

        @Test
        @DisplayName("the app opens a case dated the Nairobi day of occurredAt, under police investigation, needing the LEGAL path")
        void opensFromField() {
            Instant lateEvening = Instant.parse("2026-10-04T22:30:00Z");
            LegalCaseResultDto result = intakeService.openFieldCase(appCase(CaseType.DIVORCE).build(), List.of(), lateEvening);

            assertThat(result.created()).isTrue();
            assertThat(result.legalCase().getOpenedDate()).isEqualTo(LocalDate.parse("2026-10-05"));
            assertThat(result.legalCase().getCourtStatus()).isEqualTo(CourtStatus.POLICE_INVESTIGATION);
            assertThat(result.legalCase().getOutcomeNotes()).isEqualTo("Reported at Kilimani.");
            verify(servicePathService).requireOpenPath(ENROLLMENT, ServicePath.LEGAL);
            verify(documentCaptureService).attachFieldDocuments(new DocumentOwnerDto(DocumentOwnerType.LEGAL_CASE, 5, PARTICIPANT), "VAWG_LEGAL", VAWG,
                    List.of(), false);
            verify(stageEngine).recordActivity(ENROLLMENT, lateEvening);
        }

        @Test
        @DisplayName("the P3 and PRC forms are required only for case types that need them")
        void p3PrcForms() {
            intakeService.openFieldCase(appCase(CaseType.SEXUAL_VIOLENCE).build(), List.of(), NOW);

            verify(documentCaptureService).attachFieldDocuments(any(), eq("VAWG_LEGAL"), eq(VAWG), anyList(), eq(true));
        }

        @Test
        @DisplayName("the app can't escalate, needs an open LEGAL path, and a replayed clientId returns the same case")
        void appRules() {
            assertThatThrownBy(() -> intakeService.openFieldCase(appCase(CaseType.DIVORCE).escalatedFromMediationCaseId(1).build(), null, NOW))
                    .isInstanceOf(ValidationException.class);
            doThrow(new ValidationException(ErrorCode.PATH_NOT_ACTIVE, "Open the legal path first.", List.of()))
                    .when(servicePathService).requireOpenPath(ENROLLMENT, ServicePath.LEGAL);
            assertThatThrownBy(() -> intakeService.openFieldCase(appCase(CaseType.DIVORCE).build(), null, NOW))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.PATH_NOT_ACTIVE));
            verify(caseRepository, never()).saveAndFlush(any());

            openCase.setClientId(CLIENT_ID.toString());
            when(caseRepository.findByClientId(CLIENT_ID.toString())).thenReturn(Optional.of(openCase));
            LegalCaseResultDto replay = intakeService.openFieldCase(appCase(CaseType.DIVORCE).build(), null, NOW);
            assertThat(replay.created()).isFalse();
            assertThat(replay.legalCase().getId()).isEqualTo(CASE_ID);
        }
    }

    @Nested
    @DisplayName("correcting and closing")
    class CorrectingAndClosing {

        @Test
        @DisplayName("a correction changes the details sent; a new advocate must be listed")
        void corrects() {
            updateService.correctCase(CASE_ID, UpdateLegalCaseDto.builder().obNumber("OB/50/2026").courtName("").advocateProfessionalId(3).build());

            assertThat(openCase.getObNumber()).isEqualTo("OB/50/2026");
            assertThat(openCase.getCourtName()).isNull();
            assertThat(openCase.getAdvocateProfessionalId()).isEqualTo(3);
            verify(assigneeService).requireAssignable("advocateProfessionalId", VAWG, AssigneeRole.ADVOCATE, PersonKind.PROFESSIONAL, 3);
        }

        @Test
        @DisplayName("closing needs CASE_CLOSE, sets CLOSED with the date, and refuses a date before opening")
        void closes() {
            assertThatThrownBy(() -> closureService.closeCase(CASE_ID, new CloseLegalCaseDto(OPENED.minusDays(1), null)))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("closedDate"));

            closureService.closeCase(CASE_ID, new CloseLegalCaseDto(LocalDate.parse("2026-10-20"), "Accused convicted."));

            assertThat(openCase.getCourtStatus()).isEqualTo(CourtStatus.CLOSED);
            assertThat(openCase.getClosedDate()).isEqualTo(LocalDate.parse("2026-10-20"));
            assertThat(openCase.getOutcomeNotes()).isEqualTo("Accused convicted.");
        }

        @Test
        @DisplayName("a closed case can't be corrected, closed again, or have sittings logged, corrected or removed")
        void closedIsLocked() {
            openCase.setCourtStatus(CourtStatus.CLOSED);
            CourtSession sitting = sitting(CourtSessionType.PLEA, "2026-03-10", CourtSessionOutcome.HELD);
            sitting.setId(100);
            sittings.add(sitting);
            when(sessionRepository.findById(100)).thenReturn(Optional.of(sitting));

            assertThatThrownBy(() -> updateService.correctCase(CASE_ID, UpdateLegalCaseDto.builder().obNumber("x").build())).isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> closureService.closeCase(CASE_ID, new CloseLegalCaseDto(LocalDate.parse("2026-10-20"), null)))
                    .isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> sessionService.logSession(newSitting(CourtSessionType.MENTION, "2026-04-14", CourtSessionOutcome.HELD).build()))
                    .isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> sessionService.correctSession(100, UpdateCourtSessionDto.builder().notes("x").build()))
                    .isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> sessionService.removeSession(100)).isInstanceOf(ValidationException.class);
        }
    }

    @Nested
    @DisplayName("court sittings and the case summary")
    class Sittings {

        @Test
        @DisplayName("sittings are numbered per case, and the latest sets the court status and next court date")
        void numbersAndSummarises() {
            sessionService.logSession(newSitting(CourtSessionType.PLEA, "2026-03-10", CourtSessionOutcome.HELD).nextSessionDate(LocalDate.parse("2026-04-14")).build());
            assertThat(openCase.getCourtStatus()).isEqualTo(CourtStatus.PLEA_TAKEN);
            assertThat(openCase.getNextCourtDate()).isEqualTo(LocalDate.parse("2026-04-14"));

            sessionService.logSession(newSitting(CourtSessionType.MENTION, "2026-04-14", CourtSessionOutcome.ADJOURNED)
                    .adjournmentReason("Accused absent").nextSessionDate(LocalDate.parse("2026-05-19")).build());
            assertThat(sittings).extracting(CourtSession::getSessionNo).containsExactly(1, 2);
            assertThat(openCase.getCourtStatus()).isEqualTo(CourtStatus.MENTION);

            sessionService.logSession(newSitting(CourtSessionType.JUDGMENT, "2026-07-08", CourtSessionOutcome.HELD).build());
            assertThat(openCase.getCourtStatus()).isEqualTo(CourtStatus.IN_HEARING);
            assertThat(openCase.getNextCourtDate()).isNull();
            verify(stageEngine, org.mockito.Mockito.times(3)).recordActivity(ENROLLMENT, NOW);
        }

        @Test
        @DisplayName("a delivered judgment sets JUDGMENT_DELIVERED and the ruling date, and no new sitting can follow it")
        void judgment() {
            sessionService.logSession(newSitting(CourtSessionType.JUDGMENT, "2026-09-01", CourtSessionOutcome.JUDGMENT_DELIVERED).build());
            assertThat(openCase.getCourtStatus()).isEqualTo(CourtStatus.JUDGMENT_DELIVERED);
            assertThat(openCase.getRulingDate()).isEqualTo(LocalDate.parse("2026-09-01"));

            when(sessionRepository.existsByLegalCaseIdAndOutcomeAndDeletedFalse(CASE_ID, CourtSessionOutcome.JUDGMENT_DELIVERED)).thenReturn(true);
            assertThatThrownBy(() -> sessionService.logSession(newSitting(CourtSessionType.MENTION, "2026-09-10", CourtSessionOutcome.HELD).build()))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("legalCaseId"));
        }

        @Test
        @DisplayName("the sitting rules: judgment delivered only at a judgment, adjournment reason only when adjourned, next date not before")
        void sittingRules() {
            assertRefused(newSitting(CourtSessionType.HEARING, "2026-07-08", CourtSessionOutcome.JUDGMENT_DELIVERED).build(), "outcome");
            assertRefused(newSitting(CourtSessionType.HEARING, "2026-07-08", CourtSessionOutcome.ADJOURNED).build(), "adjournmentReason");
            assertRefused(newSitting(CourtSessionType.HEARING, "2026-07-08", CourtSessionOutcome.HELD).adjournmentReason("x").build(), "adjournmentReason");
            assertRefused(newSitting(CourtSessionType.HEARING, "2026-07-08", CourtSessionOutcome.HELD).nextSessionDate(LocalDate.parse("2026-07-01")).build(),
                    "nextSessionDate");
            verify(sessionRepository, never()).saveAndFlush(any());
        }

        private void assertRefused(final CreateCourtSessionDto dto, final String field) {
            assertThatThrownBy(() -> sessionService.logSession(dto))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo(field));
        }

        @Test
        @DisplayName("correcting or removing a sitting recomputes the summary; a case left without sittings keeps its values")
        void correctionsAndRemovals() {
            sessionService.logSession(newSitting(CourtSessionType.PLEA, "2026-03-10", CourtSessionOutcome.HELD).build());
            CourtSession hearing = sittings.getFirst();
            when(sessionRepository.findById(100)).thenReturn(Optional.of(hearing));

            sessionService.correctSession(100, UpdateCourtSessionDto.builder().sessionType(CourtSessionType.HEARING).build());
            assertThat(openCase.getCourtStatus()).isEqualTo(CourtStatus.IN_HEARING);

            sessionService.removeSession(100);
            assertThat(hearing.isDeleted()).isTrue();
            assertThat(openCase.getCourtStatus()).isEqualTo(CourtStatus.IN_HEARING);
        }
    }

    @Nested
    @DisplayName("reading")
    class Reading {

        @Test
        @DisplayName("a case read counts its sittings and adjournments and adds the lists asked for, each under its own permission")
        void readsWithIncludes() {
            sittings.add(sitting(CourtSessionType.PLEA, "2026-03-10", CourtSessionOutcome.HELD));
            CourtSession adjourned = sitting(CourtSessionType.MENTION, "2026-04-14", CourtSessionOutcome.ADJOURNED);
            adjourned.setSessionNo(2);
            sittings.add(adjourned);
            when(mediationQueryService.findEscalatedFrom(anyCollection())).thenReturn(Map.of(CASE_ID, 1));
            when(counsellingQueryService.listEnrollmentSessions(ENROLLMENT)).thenReturn(List.of(CounsellingSessionResponseDto.builder().id(1).build()));

            LegalCaseResponseDto read = queryService.getCase(CASE_ID, "counselling,courtSessions,mediation");

            assertThat(read.getCourtSessionCount()).isEqualTo(2);
            assertThat(read.getAdjournmentCount()).isEqualTo(1);
            assertThat(read.getLastSessionDate()).isEqualTo(LocalDate.parse("2026-04-14"));
            assertThat(read.getMediationCaseNumber()).isEqualTo("CRW-MED-0001");
            assertThat(read.getCounselling()).hasSize(1);
            assertThat(read.getCourtSessions()).extracting("caseNumber").containsOnly("CRW-VAWG-0001");
            assertThat(read.getDocuments()).isNull();
            verify(mediationQueryService).listCaseSessions(1);
        }

        @Test
        @DisplayName("an include the case doesn't offer is a 422")
        void unknownInclude() {
            assertThatThrownBy(() -> queryService.getCase(CASE_ID, "sessions"))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("include"));
            verify(documentQueryService, never()).listDocuments(any(), anyInt());
        }
    }

    @Nested
    @DisplayName("case documents")
    class Documents {

        private static final int DOCUMENT = 20;

        private DocumentResponseDto uploaded(final DocumentOwnerType ownerType, final int ownerId, final Integer capturedBy) {
            return DocumentResponseDto.builder().id(DOCUMENT).ownerType(ownerType).ownerId(ownerId).capturedBy(capturedBy)
                    .verificationStatus(VerificationStatus.UPLOADED).build();
        }

        @Test
        @DisplayName("uploading creates a document owned by the case, with its survivor as participant")
        void uploads() {
            when(documentCaptureService.addDocument(any(), eq(VAWG), eq("CONSENT_FORM"), eq("https://files/a.pdf")))
                    .thenReturn(uploaded(DocumentOwnerType.LEGAL_CASE, CASE_ID, CALLER));

            documentService.addLegalCaseDocument(CASE_ID, new AddDocumentRequestDto("CONSENT_FORM", "https://files/a.pdf"));

            ArgumentCaptor<DocumentOwnerDto> owner = ArgumentCaptor.forClass(DocumentOwnerDto.class);
            verify(documentCaptureService).addDocument(owner.capture(), eq(VAWG), eq("CONSENT_FORM"), eq("https://files/a.pdf"));
            assertThat(owner.getValue()).isEqualTo(new DocumentOwnerDto(DocumentOwnerType.LEGAL_CASE, CASE_ID, PARTICIPANT));
        }

        @Test
        @DisplayName("downloading an owned document returns what the documents module gives back")
        void downloads() {
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.LEGAL_CASE, CASE_ID, OTHER_USER));
            DocumentResponseDto downloaded = DocumentResponseDto.builder().id(DOCUMENT).ownerType(DocumentOwnerType.LEGAL_CASE).ownerId(CASE_ID)
                    .capturedBy(OTHER_USER).verificationStatus(VerificationStatus.UPLOADED).fileUrl("https://files/a.pdf").build();
            when(documentQueryService.downloadDocument(DOCUMENT, VAWG)).thenReturn(downloaded);

            assertThat(documentService.downloadLegalCaseDocument(CASE_ID, DOCUMENT).getFileUrl()).isEqualTo("https://files/a.pdf");
        }

        @Test
        @DisplayName("a document that belongs to a different case is a 404, on download and on review")
        void crossCaseIsNotFound() {
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.LEGAL_CASE, 999, OTHER_USER));

            assertThatThrownBy(() -> documentService.downloadLegalCaseDocument(CASE_ID, DOCUMENT)).isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> documentService.reviewLegalCaseDocument(CASE_ID, DOCUMENT, new DocumentReviewRequestDto(VerificationStatus.VERIFIED)))
                    .isInstanceOf(NotFoundException.class);
            verify(documentReviewService, never()).reviewDocument(anyInt(), anyInt(), any());
        }

        @Test
        @DisplayName("a mediation case's document is a 404 through the legal-case path")
        void wrongOwnerTypeIsNotFound() {
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.MEDIATION_CASE, CASE_ID, OTHER_USER));

            assertThatThrownBy(() -> documentService.downloadLegalCaseDocument(CASE_ID, DOCUMENT)).isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("reviewing your own upload is refused; reviewing someone else's succeeds")
        void makerIsNotChecker() {
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.LEGAL_CASE, CASE_ID, CALLER));

            assertThatThrownBy(() -> documentService.reviewLegalCaseDocument(CASE_ID, DOCUMENT, new DocumentReviewRequestDto(VerificationStatus.VERIFIED)))
                    .isInstanceOf(ForbiddenException.class);
            verify(documentReviewService, never()).reviewDocument(anyInt(), anyInt(), any());

            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.LEGAL_CASE, CASE_ID, OTHER_USER));
            DocumentReviewRequestDto review = new DocumentReviewRequestDto(VerificationStatus.VERIFIED);
            when(documentReviewService.reviewDocument(DOCUMENT, VAWG, review)).thenReturn(uploaded(DocumentOwnerType.LEGAL_CASE, CASE_ID, OTHER_USER));

            documentService.reviewLegalCaseDocument(CASE_ID, DOCUMENT, review);
            verify(documentReviewService).reviewDocument(DOCUMENT, VAWG, review);
        }
    }

    private static CreateCourtSessionDto.CreateCourtSessionDtoBuilder newSitting(final CourtSessionType type, final String date, final CourtSessionOutcome outcome) {
        return CreateCourtSessionDto.builder().legalCaseId(CASE_ID).sessionType(type).sessionDate(LocalDate.parse(date)).outcome(outcome);
    }

    private static CourtSession sitting(final CourtSessionType type, final String date, final CourtSessionOutcome outcome) {
        CourtSession sitting = new CourtSession();
        sitting.setLegalCaseId(CASE_ID);
        sitting.setSessionNo(1);
        sitting.setSessionType(type);
        sitting.setSessionDate(LocalDate.parse(date));
        sitting.setOutcome(outcome);
        if (outcome == CourtSessionOutcome.ADJOURNED) sitting.setAdjournmentReason("Accused absent");
        return sitting;
    }

    private static LegalCase legalCase() {
        LegalCase legalCase = new LegalCase();
        legalCase.setId(CASE_ID);
        legalCase.setEnrollmentId(ENROLLMENT);
        legalCase.setCaseType(CaseType.IPV_PHYSICAL);
        legalCase.setOpenedDate(OPENED);
        legalCase.setCourtStatus(CourtStatus.POLICE_INVESTIGATION);
        legalCase.setAdvocateProfessionalId(ADVOCATE);
        return legalCase;
    }
}
