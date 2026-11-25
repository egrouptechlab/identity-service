package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.dto.ProgressDto;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalQueryService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.vawg.mapper.VawgEnrollmentMapper;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import com.egroup.creawmerl.pillars.vawg.model.RiskAssessment;
import com.egroup.creawmerl.pillars.vawg.model.RiskLevel;
import com.egroup.creawmerl.pillars.vawg.repository.CounsellingSessionRepository;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.MediationCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.RiskAssessmentRepository;
import com.egroup.creawmerl.pillars.vawg.service.ServicePathService;
import com.egroup.creawmerl.shared.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("VAWG's part in its enrolments: paths, counselling progress and the register's summary")
class VawgEnrollmentExtensionTest {

    private static final int ENROLLMENT = 1;
    private static final int OTHER = 7;
    private static final int COUNSELLOR = 6;
    private static final Instant NOW = Instant.parse("2026-10-28T09:00:00Z");

    @Mock
    private ServicePathService servicePathService;
    @Mock
    private CounsellingSessionRepository counsellingRepository;
    @Mock
    private LegalCaseRepository legalCaseRepository;
    @Mock
    private MediationCaseRepository mediationCaseRepository;
    @Mock
    private RiskAssessmentRepository riskAssessmentRepository;
    @Mock
    private LiveEnrollmentService liveEnrollments;
    @Mock
    private ParticipantDirectoryService participantDirectory;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private PartnerProfessionalQueryService professionalQueryService;

    private VawgEnrollmentExtension extension;

    @BeforeEach
    void setUp() {
        extension = new VawgEnrollmentExtension(servicePathService, counsellingRepository, legalCaseRepository, mediationCaseRepository,
                riskAssessmentRepository, new RecordNameLookup(liveEnrollments, participantDirectory, userDirectoryService, professionalQueryService),
                new VawgEnrollmentMapper());
        when(userDirectoryService.findFullNames(anyCollection())).thenReturn(Map.of(COUNSELLOR, "Mercy Chebet"));
    }

    @Test
    @DisplayName("it serves VAWG and hands the paths to the service path service")
    void delegatesPaths() {
        Map<String, Object> answers = Map.of("servicePaths", List.of("LEGAL"));
        extension.onEnrolled(ENROLLMENT, answers, NOW);
        extension.addServicePath(ENROLLMENT, "MEDIATION", NOW);
        extension.onStageClosed(ENROLLMENT, "SUPPORT_PLAN", "GOALS_MET", NOW);
        when(servicePathService.findOpenServicePaths(ENROLLMENT)).thenReturn(List.of("LEGAL"));

        assertThat(extension.pillarCode()).isEqualTo("VAWG");
        assertThat(extension.findOpenServicePaths(ENROLLMENT)).containsExactly("LEGAL");
        verify(servicePathService).onEnrolled(ENROLLMENT, answers, NOW);
        verify(servicePathService).addServicePath(ENROLLMENT, "MEDIATION", NOW);
        verify(servicePathService).onStageClosed(ENROLLMENT, "SUPPORT_PLAN", "GOALS_MET", NOW);
    }

    @Test
    @DisplayName("progress counts the live counselling sessions, open-ended, last at the start of the latest session's Nairobi day")
    void progress() {
        when(counsellingRepository.findByEnrollmentIdAndDeletedFalseOrderBySessionNoAsc(ENROLLMENT))
                .thenReturn(List.of(session(1, "2026-02-14"), session(2, "2026-03-02")));

        assertThat(extension.findProgress(ENROLLMENT)).containsExactly(
                new ProgressDto("COUNSELLING_SESSIONS", 2, null, Instant.parse("2026-03-01T21:00:00Z")));
    }

    @Test
    @DisplayName("each register row gets its counselling summary, newest case number, mediation summary and latest risk level; an enrolment with none gets zeros/nulls")
    void registerFields() {
        when(counsellingRepository.findByEnrollmentIdInAndDeletedFalse(anyCollection())).thenReturn(List.of(session(1, "2026-02-14"), session(2, "2026-03-02")));
        when(legalCaseRepository.findByEnrollmentIdInAndDeletedFalse(anyCollection())).thenReturn(List.of(legalCase(1), legalCase(4)));
        when(mediationCaseRepository.findByEnrollmentIdInAndDeletedFalse(anyCollection())).thenReturn(List.of(mediation(MediationCaseOutcome.ESCALATED),
                mediation(null)));
        when(riskAssessmentRepository.findLatestByEnrollmentIdIn(anyCollection())).thenReturn(List.of(riskAssessment(RiskLevel.HIGH, "2026-03-01")));

        Map<Integer, Map<String, Object>> fields = extension.findRegisterFields(List.of(ENROLLMENT, OTHER));

        assertThat(fields.get(ENROLLMENT)).containsEntry("counsellingCount", 2)
                .containsEntry("counsellingLastDate", LocalDate.parse("2026-03-02"))
                .containsEntry("counsellingLastType", CounsellingSessionType.FOLLOW_UP)
                .containsEntry("counsellingLastCounsellor", "Mercy Chebet")
                .containsEntry("counsellingLastCounsellorKind", PersonKind.STAFF)
                .containsEntry("legalCaseNumber", "CRW-VAWG-0004")
                .containsEntry("hasLegalCase", true)
                .containsEntry("mediationCount", 2)
                .containsEntry("hasOpenMediation", true)
                .containsEntry("latestRiskLevel", RiskLevel.HIGH)
                .containsEntry("latestRiskAssessedAt", LocalDate.parse("2026-03-01"));
        assertThat(fields.get(OTHER)).containsEntry("counsellingCount", 0).containsEntry("counsellingLastDate", null)
                .containsEntry("hasLegalCase", false).containsEntry("hasOpenMediation", false)
                .containsEntry("latestRiskLevel", null).containsEntry("latestRiskAssessedAt", null);
    }

    @Test
    @DisplayName("ids with risk level resolves the real RiskLevel values; an unknown level is 422 on latestRiskLevel")
    void riskLevelFilter() {
        when(riskAssessmentRepository.findEnrollmentIdsWithLatestRiskLevelIn(Set.of(RiskLevel.HIGH, RiskLevel.SEVERE))).thenReturn(Set.of(ENROLLMENT));

        assertThat(extension.findEnrollmentIdsWithRiskLevel(Set.of("HIGH", "SEVERE"))).containsExactly(ENROLLMENT);
        assertThatThrownBy(() -> extension.findEnrollmentIdsWithRiskLevel(Set.of("EXTREME")))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("latestRiskLevel"));
    }

    private static CounsellingSession session(final int number, final String date) {
        CounsellingSession session = new CounsellingSession();
        session.setEnrollmentId(ENROLLMENT);
        session.setSessionNo(number);
        session.setSessionDate(LocalDate.parse(date));
        session.setSessionType(number == 1 ? CounsellingSessionType.PSYCHOLOGICAL_FIRST_AID : CounsellingSessionType.FOLLOW_UP);
        session.setCounsellorUserId(COUNSELLOR);
        return session;
    }

    private static LegalCase legalCase(final int id) {
        LegalCase legalCase = new LegalCase();
        legalCase.setId(id);
        legalCase.setEnrollmentId(ENROLLMENT);
        return legalCase;
    }

    private static MediationCase mediation(final MediationCaseOutcome outcome) {
        MediationCase mediation = new MediationCase();
        mediation.setEnrollmentId(ENROLLMENT);
        mediation.setOutcome(outcome);
        return mediation;
    }

    private static RiskAssessment riskAssessment(final RiskLevel level, final String date) {
        RiskAssessment assessment = new RiskAssessment();
        assessment.setEnrollmentId(ENROLLMENT);
        assessment.setRiskLevel(level);
        assessment.setAssessmentDate(LocalDate.parse(date));
        return assessment;
    }
}
