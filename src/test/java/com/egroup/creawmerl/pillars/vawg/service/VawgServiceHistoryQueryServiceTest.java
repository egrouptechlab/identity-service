package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.pillars.vawg.dto.VawgServiceItemDto;
import com.egroup.creawmerl.pillars.vawg.dto.VawgServiceKind;
import com.egroup.creawmerl.pillars.vawg.mapper.VawgServiceItemMapper;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import com.egroup.creawmerl.pillars.vawg.model.CourtSession;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionType;
import com.egroup.creawmerl.pillars.vawg.model.CourtStatus;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationSession;
import com.egroup.creawmerl.pillars.vawg.repository.CounsellingSessionRepository;
import com.egroup.creawmerl.pillars.vawg.repository.CourtSessionRepository;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.MediationCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.MediationSessionRepository;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("VawgServiceHistoryQueryService: a survivor's recent VAWG services, for rating over the channels")
class VawgServiceHistoryQueryServiceTest {

    private static final int ENROLMENT = 41;
    private static final LocalDate SINCE = LocalDate.of(2026, 9, 9);

    @Mock
    private CounsellingSessionRepository counsellingSessionRepository;
    @Mock
    private MediationCaseRepository mediationCaseRepository;
    @Mock
    private MediationSessionRepository mediationSessionRepository;
    @Mock
    private LegalCaseRepository legalCaseRepository;
    @Mock
    private CourtSessionRepository courtSessionRepository;
    @Spy
    private VawgServiceItemMapper mapper;
    @InjectMocks
    private VawgServiceHistoryQueryService service;

    @BeforeEach
    void noRows() {
        when(counsellingSessionRepository.findByEnrollmentIdInAndDeletedFalse(anyCollection())).thenReturn(List.of());
        when(mediationCaseRepository.findByEnrollmentIdInAndDeletedFalse(anyCollection())).thenReturn(List.of());
        when(mediationSessionRepository.findByMediationCaseIdInAndDeletedFalseOrderBySessionNoAsc(anyCollection())).thenReturn(List.of());
        when(legalCaseRepository.findByEnrollmentIdInAndDeletedFalse(anyCollection())).thenReturn(List.of());
        when(courtSessionRepository.findByLegalCaseIdInAndDeletedFalseOrderBySessionNoAsc(anyCollection())).thenReturn(List.of());
    }

    private static CounsellingSession counselling(final int id, final LocalDate date) {
        CounsellingSession session = new CounsellingSession();
        session.setId(id);
        session.setEnrollmentId(ENROLMENT);
        session.setSessionDate(date);
        session.setSessionType(CounsellingSessionType.PSYCHOLOGICAL_FIRST_AID);
        session.setNotes("private counselling notes");
        return session;
    }

    @Test
    @DisplayName("counselling sessions from the window are listed with their date and type; older and inactive ones aren't")
    void counsellingWindow() {
        CounsellingSession inactive = counselling(303, LocalDate.of(2026, 10, 20));
        inactive.setStatus(RecordStatus.INACTIVE.name());
        when(counsellingSessionRepository.findByEnrollmentIdInAndDeletedFalse(Set.of(ENROLMENT)))
                .thenReturn(List.of(counselling(301, SINCE), counselling(302, SINCE.minusDays(1)), inactive));

        List<VawgServiceItemDto> items = service.findRecentServices(Set.of(ENROLMENT), SINCE);

        assertThat(items).extracting("kind", "id", "enrollmentId", "date", "status", "serviceType")
                .containsExactly(tuple(VawgServiceKind.COUNSELLING_SESSION, 301, ENROLMENT, SINCE, "ACTIVE", "PSYCHOLOGICAL_FIRST_AID"));
    }

    @Test
    @DisplayName("mediation and court sessions carry their case's enrolment and type; the outcome and notes never leave")
    void mediationAndCourt() {
        MediationCase mediation = new MediationCase();
        mediation.setId(51);
        mediation.setEnrollmentId(ENROLMENT);
        mediation.setCaseType(CaseType.DIVORCE);
        mediation.setRespondentName("Someone Else");
        MediationSession sitting = new MediationSession();
        sitting.setId(61);
        sitting.setMediationCaseId(51);
        sitting.setSessionDate(LocalDate.of(2026, 10, 1));
        sitting.setNotes("private mediation notes");
        LegalCase legalCase = legalCase(71, LocalDate.of(2025, 1, 10), null);
        CourtSession hearing = new CourtSession();
        hearing.setId(81);
        hearing.setLegalCaseId(71);
        hearing.setSessionType(CourtSessionType.HEARING);
        hearing.setSessionDate(LocalDate.of(2026, 10, 2));
        hearing.setNotes("private court notes");
        when(mediationCaseRepository.findByEnrollmentIdInAndDeletedFalse(Set.of(ENROLMENT))).thenReturn(List.of(mediation));
        when(mediationSessionRepository.findByMediationCaseIdInAndDeletedFalseOrderBySessionNoAsc(Set.of(51))).thenReturn(List.of(sitting));
        when(legalCaseRepository.findByEnrollmentIdInAndDeletedFalse(Set.of(ENROLMENT))).thenReturn(List.of(legalCase));
        when(courtSessionRepository.findByLegalCaseIdInAndDeletedFalseOrderBySessionNoAsc(Set.of(71))).thenReturn(List.of(hearing));

        List<VawgServiceItemDto> items = service.findRecentServices(Set.of(ENROLMENT), SINCE);

        assertThat(items).extracting("kind", "id", "enrollmentId", "serviceType").contains(
                tuple(VawgServiceKind.MEDIATION_SESSION, 61, ENROLMENT, "DIVORCE"),
                tuple(VawgServiceKind.COURT_SESSION, 81, ENROLMENT, "HEARING"));
        assertThat(items.toString()).doesNotContain("private", "Someone Else");
    }

    @Test
    @DisplayName("a legal case is listed while open or closed within the window, dated when it opened, with its court status")
    void legalCases() {
        when(legalCaseRepository.findByEnrollmentIdInAndDeletedFalse(Set.of(ENROLMENT))).thenReturn(List.of(
                legalCase(71, LocalDate.of(2025, 1, 10), null),
                legalCase(72, LocalDate.of(2025, 2, 1), SINCE),
                legalCase(73, LocalDate.of(2025, 3, 1), SINCE.minusDays(1))));

        List<VawgServiceItemDto> items = service.findRecentServices(Set.of(ENROLMENT), SINCE);

        assertThat(items).extracting("kind", "id", "date", "status", "serviceType").containsExactlyInAnyOrder(
                tuple(VawgServiceKind.LEGAL_CASE, 71, LocalDate.of(2025, 1, 10), "IN_HEARING", "IPV_PHYSICAL"),
                tuple(VawgServiceKind.LEGAL_CASE, 72, LocalDate.of(2025, 2, 1), "IN_HEARING", "IPV_PHYSICAL"));
    }

    @Test
    @DisplayName("no enrolments, nothing to read")
    void noEnrolments() {
        assertThat(service.findRecentServices(Set.of(), SINCE)).isEmpty();
    }

    private static LegalCase legalCase(final int id, final LocalDate opened, final LocalDate closed) {
        LegalCase legalCase = new LegalCase();
        legalCase.setId(id);
        legalCase.setEnrollmentId(ENROLMENT);
        legalCase.setCaseType(CaseType.IPV_PHYSICAL);
        legalCase.setCourtStatus(CourtStatus.IN_HEARING);
        legalCase.setOpenedDate(opened);
        legalCase.setClosedDate(closed);
        legalCase.setOutcomeNotes("private outcome");
        return legalCase;
    }
}
