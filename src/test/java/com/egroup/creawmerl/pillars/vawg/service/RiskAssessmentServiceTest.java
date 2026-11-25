package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.service.assignee.AssigneeService;
import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalQueryService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.vawg.dto.CreateRiskAssessmentDto;
import com.egroup.creawmerl.pillars.vawg.dto.RiskAssessmentResultDto;
import com.egroup.creawmerl.pillars.vawg.mapper.RiskAssessmentMapper;
import com.egroup.creawmerl.pillars.vawg.model.RiskAssessment;
import com.egroup.creawmerl.pillars.vawg.model.RiskFactor;
import com.egroup.creawmerl.pillars.vawg.model.RiskLevel;
import com.egroup.creawmerl.pillars.vawg.repository.RiskAssessmentRepository;
import com.egroup.creawmerl.pillars.vawg.service.AssigneeChecks;
import com.egroup.creawmerl.pillars.vawg.service.RecordNameLookup;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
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
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Risk assessments: the app's form, its assessor and the stage advance")
class RiskAssessmentServiceTest {

    private static final int VAWG = 1;
    private static final int ENROLLMENT = 7;
    private static final int PARTICIPANT = 12;
    private static final int COUNSELLOR = 6;
    private static final Instant OCCURRED_AT = Instant.parse("2026-10-04T13:40:00Z");
    private static final UUID CLIENT_ID = UUID.fromString("c3f0a1b2-3c4d-4e5f-8a9b-0c1d2e3f4a5b");

    @Mock
    private RiskAssessmentRepository assessmentRepository;
    @Mock
    private PillarService pillarService;
    @Mock
    private LiveEnrollmentService liveEnrollments;
    @Mock
    private AssigneeService assigneeService;
    @Mock
    private StageEngine stageEngine;
    @Mock
    private ParticipantDirectoryService participantDirectory;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private PartnerProfessionalQueryService professionalQueryService;

    private RiskAssessmentService service;

    @BeforeEach
    void setUp() {
        service = new RiskAssessmentService(assessmentRepository, new VawgAccess(pillarService, liveEnrollments),
                new AssigneeChecks(assigneeService), stageEngine,
                new RecordNameLookup(liveEnrollments, participantDirectory, userDirectoryService, professionalQueryService), new RiskAssessmentMapper());
        when(pillarService.findActivePillarId("VAWG")).thenReturn(Optional.of(VAWG));
        when(liveEnrollments.findLiveEnrollment(ENROLLMENT)).thenReturn(Optional.of(new LiveEnrollmentDto(ENROLLMENT, PARTICIPANT, VAWG, 2, "Intake")));
        when(liveEnrollments.findParticipantIds(anyCollection())).thenReturn(Map.of(ENROLLMENT, PARTICIPANT));
        when(userDirectoryService.findFullNames(anyCollection())).thenReturn(Map.of(COUNSELLOR, "Mercy Chebet"));
        when(assessmentRepository.findByClientId(anyString())).thenReturn(Optional.empty());
        when(assessmentRepository.saveAndFlush(any(RiskAssessment.class))).thenAnswer(call -> {
            RiskAssessment saved = call.getArgument(0);
            saved.setId(31);
            return saved;
        });
    }

    private static CreateRiskAssessmentDto.CreateRiskAssessmentDtoBuilder assessment() {
        return CreateRiskAssessmentDto.builder().enrollmentId(ENROLLMENT).clientId(CLIENT_ID).assessmentDate(LocalDate.parse("2026-10-04"))
                .assessedByUserId(COUNSELLOR).riskLevel(RiskLevel.HIGH).riskFactors(List.of(RiskFactor.THREATS_TO_KILL, RiskFactor.STALKING))
                .safetyPlan("Stay with sister in Kawangware.");
    }

    @Test
    @DisplayName("an assessment is saved as sent, immediate danger defaulting to false, and advances the enrolment to RISK_ASSESSMENT")
    void records() {
        RiskAssessmentResultDto result = service.recordAssessment(assessment().build(), OCCURRED_AT);

        assertThat(result.created()).isTrue();
        assertThat(result.assessment().getRiskFactors()).containsExactly(RiskFactor.THREATS_TO_KILL, RiskFactor.STALKING);
        assertThat(result.assessment().isInImmediateDanger()).isFalse();
        assertThat(result.assessment().getSafetyPlan()).isEqualTo("Stay with sister in Kawangware.");
        assertThat(result.assessment().getAssessedByName()).isEqualTo("Mercy Chebet");
        verify(assigneeService).requireAssignable("assessedBy", VAWG, AssigneeRole.COUNSELLOR, PersonKind.STAFF, COUNSELLOR);
        verify(stageEngine).advanceTo(ENROLLMENT, "RISK_ASSESSMENT", SourceChannel.MOBILE, OCCURRED_AT);
    }

    @Test
    @DisplayName("an assessment without an assessor, or with two, is a 422 and saves nothing")
    void needsOneAssessor() {
        assertThatThrownBy(() -> service.recordAssessment(assessment().assessedByUserId(null).build(), OCCURRED_AT))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("assessedBy"));
        assertThatThrownBy(() -> service.recordAssessment(assessment().assessedByName("Sr. Agnes").build(), OCCURRED_AT))
                .isInstanceOf(ValidationException.class);
        verify(assessmentRepository, never()).saveAndFlush(any());
        verify(stageEngine, never()).advanceTo(org.mockito.ArgumentMatchers.anyInt(), anyString(), any(), any());
    }

    @Test
    @DisplayName("a replayed clientId returns the same assessment and advances nothing")
    void replay() {
        RiskAssessment earlier = new RiskAssessment();
        earlier.setId(31);
        earlier.setEnrollmentId(ENROLLMENT);
        earlier.setRiskLevel(RiskLevel.HIGH);
        earlier.setRiskFactors(List.of(RiskFactor.STALKING));
        when(assessmentRepository.findByClientId(CLIENT_ID.toString())).thenReturn(Optional.of(earlier));

        RiskAssessmentResultDto result = service.recordAssessment(assessment().build(), OCCURRED_AT);

        assertThat(result.created()).isFalse();
        assertThat(result.assessment().getId()).isEqualTo(31);
        verify(stageEngine, never()).advanceTo(org.mockito.ArgumentMatchers.anyInt(), anyString(), any(), any());
    }
}
