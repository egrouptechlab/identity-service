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
import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalQueryService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.vawg.dto.CloseMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateMediationSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationCaseFiltersDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionResultDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateMediationSessionDto;
import com.egroup.creawmerl.pillars.vawg.mapper.MediationCaseMapper;
import com.egroup.creawmerl.pillars.vawg.mapper.MediationSessionMapper;
import com.egroup.creawmerl.pillars.vawg.model.AgreementOutcome;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import com.egroup.creawmerl.pillars.vawg.model.MediationSession;
import com.egroup.creawmerl.pillars.vawg.model.MediationSessionOutcome;
import com.egroup.creawmerl.pillars.vawg.model.MediationStatus;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import com.egroup.creawmerl.pillars.vawg.repository.MediationCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.MediationSessionRepository;
import com.egroup.creawmerl.pillars.vawg.service.RecordNameLookup;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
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
import org.springframework.data.domain.PageImpl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Mediation: opening, correcting, closing, escalating, sittings from both channels, and reading")
class MediationServicesTest {

    private static final int VAWG = 1;
    private static final int ENROLLMENT = 7;
    private static final int PARTICIPANT = 12;
    private static final int CASE_ID = 3;
    private static final int CALLER = 4;
    private static final int OTHER_USER = 9;
    private static final LocalDate OPENED = LocalDate.parse("2026-09-10");
    private static final Instant NOW = Instant.parse("2026-10-28T09:00:00Z");
    private static final Instant OCCURRED_AT = Instant.parse("2026-10-20T10:00:00Z");
    private static final UUID CLIENT_ID = UUID.fromString("c3f0a1b2-3c4d-4e5f-8a9b-0c1d2e3f4a5b");

    @Mock
    private MediationCaseRepository caseRepository;
    @Mock
    private MediationSessionRepository sessionRepository;
    @Mock
    private PillarService pillarService;
    @Mock
    private LiveEnrollmentService liveEnrollments;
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
    private LegalQueryService legalQueryService;
    @Mock
    private ParticipantDirectoryService participantDirectory;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private PartnerProfessionalQueryService professionalQueryService;

    private MediationQueryService queryService;
    private MediationCaseService caseService;
    private MediationSessionService sessionService;
    private CaseDocumentService documentService;
    private MediationCase openCase;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        VawgAccess access = new VawgAccess(pillarService, liveEnrollments);
        RecordNameLookup nameLookup = new RecordNameLookup(liveEnrollments, participantDirectory, userDirectoryService, professionalQueryService);
        MediationCaseMapper caseMapper = new MediationCaseMapper();
        MediationSessionMapper sessionMapper = new MediationSessionMapper();
        queryService = new MediationQueryService(caseRepository, sessionRepository, access, nameLookup, documentQueryService, caseMapper, sessionMapper);
        caseService = new MediationCaseService(caseRepository, queryService, access, stageEngine, caseMapper, clock);
        sessionService = new MediationSessionService(sessionRepository, queryService, caseService, access, servicePathService, stageEngine,
                documentCaptureService, sessionMapper, clock);
        documentService = new CaseDocumentService(legalQueryService, queryService, access, liveEnrollments, documentCaptureService,
                documentQueryService, documentReviewService, new PortalDocumentMapper());

        SignedInUser.signIn(CALLER);
        openCase = mediation();
        when(pillarService.findActivePillarId("VAWG")).thenReturn(Optional.of(VAWG));
        when(liveEnrollments.findLiveEnrollment(ENROLLMENT)).thenReturn(Optional.of(new LiveEnrollmentDto(ENROLLMENT, PARTICIPANT, VAWG, 4, "Intake")));
        when(liveEnrollments.findParticipantIds(anyCollection())).thenReturn(Map.of(ENROLLMENT, PARTICIPANT));
        when(participantDirectory.findParticipantNames(anyCollection())).thenReturn(Map.of(PARTICIPANT, "Wanjiru Kamau"));
        when(caseRepository.findById(CASE_ID)).thenAnswer(call -> Optional.of(openCase));
        when(caseRepository.findAllById(anyCollection())).thenAnswer(call -> List.of(openCase));
        when(caseRepository.saveAndFlush(any(MediationCase.class))).thenAnswer(call -> {
            MediationCase saved = call.getArgument(0);
            if (saved.getId() == null) saved.setId(9);
            return saved;
        });
        when(sessionRepository.findByClientId(anyString())).thenReturn(Optional.empty());
        when(sessionRepository.findLastSessionNo(anyInt())).thenReturn(2);
        when(sessionRepository.findByMediationCaseIdInAndDeletedFalseOrderBySessionNoAsc(anyCollection())).thenReturn(List.of());
        when(sessionRepository.saveAndFlush(any(MediationSession.class))).thenAnswer(call -> {
            MediationSession saved = call.getArgument(0);
            saved.setId(50);
            return saved;
        });
    }

    @Nested
    @DisplayName("mediations")
    class Cases {

        @Test
        @DisplayName("the portal opens a mediation with no outcome, for a live VAWG enrolment")
        void opens() {
            MediationCaseResponseDto opened = caseService.openCase(CreateMediationCaseDto.builder().enrollmentId(ENROLLMENT)
                    .caseType(CaseType.DIVORCE).openedDate(OPENED).mediator("Amina Wekesa").respondentName("Husband").build());

            assertThat(opened.getCaseNumber()).isEqualTo("CRW-MED-0009");
            assertThat(opened.getMediationStatus()).isEqualTo(MediationStatus.OPEN);
            assertThat(opened.getCaseTypeRoute()).isEqualTo(CaseType.DIVORCE.getDefaultRoute());
            assertThat(opened.getRespondentName()).isEqualTo("Husband");
            verify(stageEngine).recordActivity(ENROLLMENT, NOW);
        }

        @Test
        @DisplayName("a closed mediation can't be edited")
        void closedCantBeEdited() {
            openCase.setOutcome(MediationCaseOutcome.WITHDRAWN);

            assertThatThrownBy(() -> caseService.editCase(CASE_ID, new UpdateMediationCaseDto(null, "Grace", null))).isInstanceOf(ValidationException.class);
        }

        @Test
        @DisplayName("closing sets the outcome and date; RESOLVED keeps its terms")
        void closes() {
            caseService.closeCase(CASE_ID, new CloseMediationCaseDto(MediationCaseOutcome.RESOLVED, LocalDate.parse("2026-10-01"), " Monthly maintenance "));

            assertThat(openCase.getOutcome()).isEqualTo(MediationCaseOutcome.RESOLVED);
            assertThat(openCase.getClosedDate()).isEqualTo(LocalDate.parse("2026-10-01"));
            assertThat(openCase.getAgreementTerms()).isEqualTo("Monthly maintenance");
        }

        @Test
        @DisplayName("closing refuses ESCALATED, a date before opening, RESOLVED without terms, other outcomes with terms, and a closed mediation")
        void closingRules() {
            assertClosingRefused(new CloseMediationCaseDto(MediationCaseOutcome.ESCALATED, OPENED, null), "outcome");
            assertClosingRefused(new CloseMediationCaseDto(MediationCaseOutcome.UNRESOLVED, OPENED.minusDays(1), null), "closedDate");
            assertClosingRefused(new CloseMediationCaseDto(MediationCaseOutcome.RESOLVED, OPENED, " "), "agreementTerms");
            assertClosingRefused(new CloseMediationCaseDto(MediationCaseOutcome.WITHDRAWN, OPENED, "Terms"), "agreementTerms");
            openCase.setOutcome(MediationCaseOutcome.UNRESOLVED);
            assertClosingRefused(new CloseMediationCaseDto(MediationCaseOutcome.WITHDRAWN, OPENED, null), "mediationCaseId");
        }

        private void assertClosingRefused(final CloseMediationCaseDto dto, final String field) {
            assertThatThrownBy(() -> caseService.closeCase(CASE_ID, dto))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo(field));
        }

        @Test
        @DisplayName("escalation closes the open mediation as ESCALATED into the case, on the case's opening date")
        void escalates() {
            caseService.escalate(CASE_ID, 5, ENROLLMENT, LocalDate.parse("2026-10-02"));

            assertThat(openCase.getOutcome()).isEqualTo(MediationCaseOutcome.ESCALATED);
            assertThat(openCase.getClosedDate()).isEqualTo(LocalDate.parse("2026-10-02"));
            assertThat(openCase.getEscalatedToLegalCaseId()).isEqualTo(5);
        }

        @Test
        @DisplayName("escalation refuses another survivor's mediation, a closed one, and a case opened before it")
        void escalationRules() {
            assertThatThrownBy(() -> caseService.escalate(CASE_ID, 5, 99, OPENED)).isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> caseService.escalate(CASE_ID, 5, ENROLLMENT, OPENED.minusDays(1)))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("openedDate"));
            openCase.setOutcome(MediationCaseOutcome.WITHDRAWN);
            assertThatThrownBy(() -> caseService.escalate(CASE_ID, 5, ENROLLMENT, OPENED)).isInstanceOf(ValidationException.class);
        }
    }

    @Nested
    @DisplayName("sittings")
    class Sittings {

        private CreateMediationSessionDto.CreateMediationSessionDtoBuilder sitting() {
            return CreateMediationSessionDto.builder().mediationCaseId(CASE_ID).sessionDate(LocalDate.parse("2026-10-16"))
                    .outcome(MediationSessionOutcome.HELD).venue("Police gender desk").notes("Parties heard.");
        }

        @Test
        @DisplayName("the portal logs the next number for the mediation, removed ones counted")
        void logs() {
            MediationSessionResponseDto logged = sessionService.logSession(sitting().nextSessionDate(LocalDate.parse("2026-10-30")).build());

            assertThat(logged.getSessionNo()).isEqualTo(3);
            assertThat(logged.getCaseNumber()).isEqualTo("CRW-MED-0003");
            assertThat(logged.getParticipantName()).isEqualTo("Wanjiru Kamau");
            verify(stageEngine).recordActivity(ENROLLMENT, NOW);
        }

        @Test
        @DisplayName("an adjourned sitting needs its reason, no other has one, and the next date isn't before the sitting")
        void sittingRules() {
            assertSittingRefused(sitting().outcome(MediationSessionOutcome.ADJOURNED).build(), "adjournmentReason");
            assertSittingRefused(sitting().adjournmentReason("Respondent absent").build(), "adjournmentReason");
            assertSittingRefused(sitting().nextSessionDate(LocalDate.parse("2026-10-15")).build(), "nextSessionDate");
            assertSittingRefused(sitting().agreementOutcome(AgreementOutcome.PARTIAL_AGREEMENT).build(), "agreementTerms");
            sessionService.logSession(sitting().outcome(MediationSessionOutcome.ADJOURNED).adjournmentReason("Respondent absent").build());
        }

        private void assertSittingRefused(final CreateMediationSessionDto dto, final String field) {
            assertThatThrownBy(() -> sessionService.logSession(dto))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo(field));
        }

        @Test
        @DisplayName("nothing can be logged, corrected or removed on a closed mediation")
        void closedIsLocked() {
            openCase.setOutcome(MediationCaseOutcome.RESOLVED);
            MediationSession sitting = new MediationSession();
            sitting.setId(50);
            sitting.setMediationCaseId(CASE_ID);
            when(sessionRepository.findById(50)).thenReturn(Optional.of(sitting));

            assertThatThrownBy(() -> sessionService.logSession(sitting().build())).isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> sessionService.correctSession(50, UpdateMediationSessionDto.builder().notes("x").build()))
                    .isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> sessionService.removeSession(50)).isInstanceOf(ValidationException.class);
            verify(sessionRepository, never()).save(any());
        }

        @Test
        @DisplayName("a correction re-checks the rules; removing marks the sitting deleted")
        void correctsAndRemoves() {
            MediationSession sitting = new MediationSession();
            sitting.setId(50);
            sitting.setMediationCaseId(CASE_ID);
            sitting.setSessionDate(LocalDate.parse("2026-10-16"));
            sitting.setOutcome(MediationSessionOutcome.HELD);
            when(sessionRepository.findById(50)).thenReturn(Optional.of(sitting));

            assertThatThrownBy(() -> sessionService.correctSession(50, UpdateMediationSessionDto.builder().outcome(MediationSessionOutcome.ADJOURNED).build()))
                    .isInstanceOf(ValidationException.class);
            sitting.setOutcome(MediationSessionOutcome.HELD);
            sessionService.removeSession(50);
            assertThat(sitting.isDeleted()).isTrue();
        }

        @Test
        @DisplayName("the app's first sitting opens a mediation with its case type, date and mediator, as HELD, with the documents on the mediation")
        void appOpensMediation() {
            when(caseRepository.findFirstByEnrollmentIdAndOutcomeIsNullAndDeletedFalseOrderByIdDesc(ENROLLMENT)).thenReturn(Optional.empty());
            when(caseRepository.findAllById(anyCollection())).thenAnswer(call -> List.of(openCase, opened()));

            MediationSessionResultDto result = sessionService.logFieldSession(ENROLLMENT, CaseType.DIVORCE,
                    sitting().mediationCaseId(null).outcome(null).mediator("Amina Wekesa").clientId(CLIENT_ID).build(), List.of(), OCCURRED_AT);

            ArgumentCaptor<MediationCase> newCase = ArgumentCaptor.forClass(MediationCase.class);
            verify(caseRepository).saveAndFlush(newCase.capture());
            assertThat(newCase.getValue().getCaseType()).isEqualTo(CaseType.DIVORCE);
            assertThat(newCase.getValue().getOpenedDate()).isEqualTo(LocalDate.parse("2026-10-16"));
            assertThat(newCase.getValue().getMediator()).isEqualTo("Amina Wekesa");
            assertThat(result.created()).isTrue();
            assertThat(result.session().getOutcome()).isEqualTo(MediationSessionOutcome.HELD);
            assertThat(result.session().getMediationCaseId()).isEqualTo(9);
            verify(servicePathService).requireOpenPath(ENROLLMENT, ServicePath.MEDIATION);
            verify(documentCaptureService).attachFieldDocuments(new DocumentOwnerDto(DocumentOwnerType.MEDIATION_CASE, 9, PARTICIPANT),
                    "VAWG_MEDIATION_SESSION", VAWG, List.of());
            verify(stageEngine).recordActivity(ENROLLMENT, OCCURRED_AT);
        }

        @Test
        @DisplayName("the app's sitting goes on the open mediation; without one and without a case type it is a 422 on caseType")
        void appUsesOpenMediation() {
            when(caseRepository.findFirstByEnrollmentIdAndOutcomeIsNullAndDeletedFalseOrderByIdDesc(ENROLLMENT)).thenReturn(Optional.of(openCase));
            MediationSessionResultDto result = sessionService.logFieldSession(ENROLLMENT, null,
                    sitting().mediationCaseId(null).mediator("Amina").clientId(CLIENT_ID).build(), null, OCCURRED_AT);
            assertThat(result.session().getMediationCaseId()).isEqualTo(CASE_ID);

            when(caseRepository.findFirstByEnrollmentIdAndOutcomeIsNullAndDeletedFalseOrderByIdDesc(ENROLLMENT)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> sessionService.logFieldSession(ENROLLMENT, null,
                    sitting().mediationCaseId(null).mediator("Amina").clientId(UUID.randomUUID()).build(), null, OCCURRED_AT))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("caseType"));
        }

        @Test
        @DisplayName("the app needs the MEDIATION path and a mediator, and an agreement reached needs its terms")
        void appRules() {
            when(caseRepository.findFirstByEnrollmentIdAndOutcomeIsNullAndDeletedFalseOrderByIdDesc(ENROLLMENT)).thenReturn(Optional.of(openCase));
            assertThatThrownBy(() -> sessionService.logFieldSession(ENROLLMENT, null, sitting().clientId(CLIENT_ID).build(), null, OCCURRED_AT))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("mediator"));
            assertThatThrownBy(() -> sessionService.logFieldSession(ENROLLMENT, null, sitting().mediator("Amina").clientId(CLIENT_ID)
                    .agreementOutcome(AgreementOutcome.AGREEMENT_REACHED).build(), null, OCCURRED_AT))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("agreementTerms"));

            doThrow(new ValidationException(ErrorCode.PATH_NOT_ACTIVE, "Open the mediation path first.", List.of()))
                    .when(servicePathService).requireOpenPath(ENROLLMENT, ServicePath.MEDIATION);
            assertThatThrownBy(() -> sessionService.logFieldSession(ENROLLMENT, null, sitting().mediator("Amina").clientId(CLIENT_ID).build(), null, OCCURRED_AT))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.PATH_NOT_ACTIVE));
            verify(sessionRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("a replayed clientId returns the same sitting and logs nothing")
        void replay() {
            MediationSession earlier = new MediationSession();
            earlier.setId(50);
            earlier.setMediationCaseId(CASE_ID);
            when(sessionRepository.findByClientId(CLIENT_ID.toString())).thenReturn(Optional.of(earlier));

            MediationSessionResultDto result = sessionService.logFieldSession(ENROLLMENT, null, sitting().clientId(CLIENT_ID).build(), null, OCCURRED_AT);

            assertThat(result.created()).isFalse();
            assertThat(result.session().getId()).isEqualTo(50);
            verify(sessionRepository, never()).saveAndFlush(any());
        }
    }

    @Nested
    @DisplayName("reading")
    class Reading {

        @Test
        @DisplayName("the OPEN status filter asks for mediations without an outcome; no filter asks for every status")
        void statusFilter() {
            when(caseRepository.findWithFilters(any(), anyBooleanArg(), any(), any())).thenReturn(new PageImpl<>(List.of(openCase)));
            MediationCaseFiltersDto filters = new MediationCaseFiltersDto();
            filters.setMediationStatus(MediationStatus.OPEN);
            queryService.listCases(filters);
            verify(caseRepository).findWithFilters(isNull(), eq(false), isNull(), any());

            filters.setMediationStatus(MediationStatus.RESOLVED);
            queryService.listCases(filters);
            verify(caseRepository).findWithFilters(isNull(), eq(false), eq(MediationCaseOutcome.RESOLVED), any());
        }

        @Test
        @DisplayName("one mediation summarises its latest sitting and adds the sittings asked for; the next date goes once closed")
        void summary() {
            MediationSession first = sittingOn(1, "2026-09-18", "2026-10-16");
            MediationSession second = sittingOn(2, "2026-10-16", "2026-10-30");
            when(sessionRepository.findByMediationCaseIdInAndDeletedFalseOrderBySessionNoAsc(anyCollection())).thenReturn(List.of(first, second));

            MediationCaseResponseDto read = queryService.getCase(CASE_ID, "sessions");
            assertThat(read.getSessionCount()).isEqualTo(2);
            assertThat(read.getLastSessionDate()).isEqualTo(LocalDate.parse("2026-10-16"));
            assertThat(read.getNextSessionDate()).isEqualTo(LocalDate.parse("2026-10-30"));
            assertThat(read.getSessions()).hasSize(2);
            assertThat(read.getDocuments()).isNull();

            openCase.setOutcome(MediationCaseOutcome.UNRESOLVED);
            assertThat(queryService.getCase(CASE_ID, null).getNextSessionDate()).isNull();
        }

        @Test
        @DisplayName("an include the mediation doesn't offer is a 422")
        void unknownInclude() {
            assertThatThrownBy(() -> queryService.getCase(CASE_ID, "sessions,courtSessions"))
                    .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("include"));
        }

        private MediationSession sittingOn(final int number, final String date, final String next) {
            MediationSession sitting = new MediationSession();
            sitting.setId(40 + number);
            sitting.setMediationCaseId(CASE_ID);
            sitting.setSessionNo(number);
            sitting.setSessionDate(LocalDate.parse(date));
            sitting.setNextSessionDate(LocalDate.parse(next));
            sitting.setOutcome(MediationSessionOutcome.HELD);
            return sitting;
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
        @DisplayName("uploading creates a document owned by the mediation, with its survivor as participant")
        void uploads() {
            when(documentCaptureService.addDocument(any(), eq(VAWG), eq("AGREEMENT"), eq("https://files/b.pdf")))
                    .thenReturn(uploaded(DocumentOwnerType.MEDIATION_CASE, CASE_ID, CALLER));

            documentService.addMediationCaseDocument(CASE_ID, new AddDocumentRequestDto("AGREEMENT", "https://files/b.pdf"));

            ArgumentCaptor<DocumentOwnerDto> owner = ArgumentCaptor.forClass(DocumentOwnerDto.class);
            verify(documentCaptureService).addDocument(owner.capture(), eq(VAWG), eq("AGREEMENT"), eq("https://files/b.pdf"));
            assertThat(owner.getValue()).isEqualTo(new DocumentOwnerDto(DocumentOwnerType.MEDIATION_CASE, CASE_ID, PARTICIPANT));
        }

        @Test
        @DisplayName("downloading an owned document returns what the documents module gives back")
        void downloads() {
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.MEDIATION_CASE, CASE_ID, OTHER_USER));
            DocumentResponseDto downloaded = DocumentResponseDto.builder().id(DOCUMENT).ownerType(DocumentOwnerType.MEDIATION_CASE).ownerId(CASE_ID)
                    .capturedBy(OTHER_USER).verificationStatus(VerificationStatus.UPLOADED).fileUrl("https://files/b.pdf").build();
            when(documentQueryService.downloadDocument(DOCUMENT, VAWG)).thenReturn(downloaded);

            assertThat(documentService.downloadMediationCaseDocument(CASE_ID, DOCUMENT).getFileUrl()).isEqualTo("https://files/b.pdf");
        }

        @Test
        @DisplayName("a document that belongs to a different mediation is a 404, on download and on review")
        void crossCaseIsNotFound() {
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.MEDIATION_CASE, 999, OTHER_USER));

            assertThatThrownBy(() -> documentService.downloadMediationCaseDocument(CASE_ID, DOCUMENT)).isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> documentService.reviewMediationCaseDocument(CASE_ID, DOCUMENT, new DocumentReviewRequestDto(VerificationStatus.VERIFIED)))
                    .isInstanceOf(NotFoundException.class);
            verify(documentReviewService, never()).reviewDocument(anyInt(), anyInt(), any());
        }

        @Test
        @DisplayName("a legal case's document is a 404 through the mediation-case path")
        void wrongOwnerTypeIsNotFound() {
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.LEGAL_CASE, CASE_ID, OTHER_USER));

            assertThatThrownBy(() -> documentService.downloadMediationCaseDocument(CASE_ID, DOCUMENT)).isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("reviewing your own upload is refused; reviewing someone else's succeeds")
        void makerIsNotChecker() {
            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.MEDIATION_CASE, CASE_ID, CALLER));

            assertThatThrownBy(() -> documentService.reviewMediationCaseDocument(CASE_ID, DOCUMENT, new DocumentReviewRequestDto(VerificationStatus.VERIFIED)))
                    .isInstanceOf(ForbiddenException.class);
            verify(documentReviewService, never()).reviewDocument(anyInt(), anyInt(), any());

            when(documentQueryService.findDocument(DOCUMENT)).thenReturn(uploaded(DocumentOwnerType.MEDIATION_CASE, CASE_ID, OTHER_USER));
            DocumentReviewRequestDto review = new DocumentReviewRequestDto(VerificationStatus.VERIFIED);
            when(documentReviewService.reviewDocument(DOCUMENT, VAWG, review)).thenReturn(uploaded(DocumentOwnerType.MEDIATION_CASE, CASE_ID, OTHER_USER));

            documentService.reviewMediationCaseDocument(CASE_ID, DOCUMENT, review);
            verify(documentReviewService).reviewDocument(DOCUMENT, VAWG, review);
        }
    }

    private static boolean anyBooleanArg() {
        return org.mockito.ArgumentMatchers.anyBoolean();
    }

    private static MediationCase mediation() {
        MediationCase mediationCase = new MediationCase();
        mediationCase.setId(CASE_ID);
        mediationCase.setEnrollmentId(ENROLLMENT);
        mediationCase.setCaseType(CaseType.DIVORCE);
        mediationCase.setOpenedDate(OPENED);
        return mediationCase;
    }

    private static MediationCase opened() {
        MediationCase mediationCase = mediation();
        mediationCase.setId(9);
        return mediationCase;
    }
}
