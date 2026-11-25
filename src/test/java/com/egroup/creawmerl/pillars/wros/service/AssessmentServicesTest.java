package com.egroup.creawmerl.pillars.wros.service;

import com.egroup.creawmerl.pillars.wros.dto.AssessmentScoreResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.AddAssessmentDocumentDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentScoreDto;
import com.egroup.creawmerl.pillars.wros.dto.UpdateAssessmentCheckDto;
import com.egroup.creawmerl.pillars.wros.dto.UpdateAssessmentDto;
import com.egroup.creawmerl.pillars.wros.mapper.AssessmentMapper;
import com.egroup.creawmerl.pillars.wros.model.AssessmentDocumentCheck;
import com.egroup.creawmerl.pillars.wros.model.AssessmentCriterion;
import com.egroup.creawmerl.pillars.wros.model.AssessmentInstrument;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessment;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessmentScore;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentCriterionRepository;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentDocumentCheckRepository;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentInstrumentRepository;
import com.egroup.creawmerl.pillars.wros.repository.OrganisationAssessmentRepository;
import com.egroup.creawmerl.pillars.wros.repository.OrganisationAssessmentScoreRepository;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.participants.dto.OrganisationAssessmentDto;
import com.egroup.creawmerl.platform.participants.service.organisation.OrganisationQueryService;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.support.SignedInUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@DisplayName("WRO assessment services")
class AssessmentServicesTest {

    private static final int USER = 7;
    private static final int ORG = 3;
    private static final int ASSESSMENT = 44;

    @Mock private OrganisationAssessmentRepository assessmentRepository;
    @Mock private AssessmentInstrumentRepository instrumentRepository;
    @Mock private AssessmentCriterionRepository criterionRepository;
    @Mock private OrganisationAssessmentScoreRepository scoreRepository;
    @Mock private AssessmentDocumentCheckRepository checkRepository;
    @Mock private OrganisationQueryService organisationQueryService;
    @Mock private DocumentQueryService documentQueryService;
    @Mock private DocumentCaptureService documentCaptureService;
    @Mock private AssessmentMapper assessmentMapper;
    @Mock private AssessmentQueryService queryService;
    @Mock private WrosAccess access;

    private AssessmentIntakeService intakeService;
    private AssessmentScoreService scoreService;
    private AssessmentRecommendationService recommendationService;

    @BeforeEach
    void setUp() {
        SignedInUser.signIn(USER);
        intakeService = new AssessmentIntakeService(assessmentRepository, instrumentRepository, organisationQueryService,
                assessmentMapper, queryService, access);
        scoreService = new AssessmentScoreService(scoreRepository, criterionRepository, instrumentRepository,
                queryService, assessmentMapper, access);
        recommendationService = new AssessmentRecommendationService(assessmentRepository, queryService,
                organisationQueryService, access);
    }

    @Test
    @DisplayName("creating an assessment validates its organisation and instrument and starts due diligence")
    void createAssessment() {
        CreateAssessmentDto request = new CreateAssessmentDto(ORG, 1, null, "award");
        OrganisationAssessmentDto organisation = new OrganisationAssessmentDto(ORG, "WRO", "NOT_STARTED");
        OrganisationAssessment assessment = new OrganisationAssessment();
        when(organisationQueryService.findForAssessments(List.of(ORG))).thenReturn(Map.of(ORG, organisation));
        when(instrumentRepository.findByIdAndDeletedFalseAndStatus(1, "ACTIVE")).thenReturn(Optional.of(new AssessmentInstrument()));
        when(assessmentMapper.toNewAssessment(request, USER)).thenReturn(assessment);
        when(queryService.toWriteResponse(assessment)).thenReturn(null);

        intakeService.createAssessment(request);

        verify(access).require(PermissionCode.RECORD_WRITE);
        verify(assessmentRepository).saveAndFlush(assessment);
        verify(organisationQueryService).updateDueDiligenceStatus(ORG, OrganisationAssessmentDto.DUE_DILIGENCE_IN_PROGRESS);
    }

    @Test
    @DisplayName("creating against a missing or deleted organisation fails before persistence")
    void missingOrganisation() {
        when(organisationQueryService.findForAssessments(List.of(ORG))).thenReturn(Map.of());

        assertThatThrownBy(() -> intakeService.createAssessment(new CreateAssessmentDto(ORG, 1, null, null)))
                .isInstanceOf(NotFoundException.class);
        verify(assessmentRepository, never()).saveAndFlush(any());
        verify(instrumentRepository, never()).findByIdAndDeletedFalseAndStatus(any(Integer.class), any());
    }

    @Test
    @DisplayName("scores must use a criterion from the same instrument and stay within its configured range")
    void scoreRangeAndInstrument() {
        OrganisationAssessment assessment = assessment();
        AssessmentCriterion criterion = criterion(1, 5);
        AssessmentInstrument instrument = instrument("1-5");
        OrganisationAssessmentScore score = new OrganisationAssessmentScore();
        when(queryService.findLiveAssessment(ASSESSMENT)).thenReturn(assessment);
        when(criterionRepository.findByIdAndDeletedFalse(12)).thenReturn(Optional.of(criterion));
        when(scoreRepository.existsByAssessmentIdAndCriterionId(ASSESSMENT, 12)).thenReturn(false);
        when(instrumentRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(instrument));
        when(assessmentMapper.toNewScore(any())).thenReturn(score);
        when(scoreRepository.saveAndFlush(score)).thenReturn(score);
        when(assessmentMapper.toScoreResponse(score, criterion)).thenReturn(AssessmentScoreResponseDto.builder()
                .id(1)
                .status("ACTIVE")
                .deleted(false)
                .assessmentId(ASSESSMENT)
                .criterionId(12)
                .score(4)
                .criterionLabel("Governance")
                .criterionMax(5)
                .build());

        assertThat(scoreService.recordScore(new CreateAssessmentScoreDto(ASSESSMENT, 12, 4)).getScore()).isEqualTo(4);
        assertThatThrownBy(() -> scoreService.recordScore(new CreateAssessmentScoreDto(ASSESSMENT, 12, 6)))
                .isInstanceOf(ValidationException.class);

        AssessmentCriterion unrelated = criterion(2, 5);
        when(criterionRepository.findByIdAndDeletedFalse(13)).thenReturn(Optional.of(unrelated));
        assertThatThrownBy(() -> scoreService.recordScore(new CreateAssessmentScoreDto(ASSESSMENT, 13, 3)))
                .isInstanceOf(ValidationException.class);
        verify(scoreRepository).saveAndFlush(score);
    }

    @Test
    @DisplayName("a criterion can be scored only once, including after soft deletion")
    void duplicateScore() {
        when(queryService.findLiveAssessment(ASSESSMENT)).thenReturn(assessment());
        when(criterionRepository.findByIdAndDeletedFalse(12)).thenReturn(Optional.of(criterion(1, 5)));
        when(scoreRepository.existsByAssessmentIdAndCriterionId(ASSESSMENT, 12)).thenReturn(true);

        assertThatThrownBy(() -> scoreService.recordScore(new CreateAssessmentScoreDto(ASSESSMENT, 12, 4)))
                .isInstanceOf(ValidationException.class);
        verify(scoreRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("an approver different from the assessor records the final recommendation and passes due diligence")
    void approveRecommendation() {
        OrganisationAssessment assessment = assessment();
        assessment.setRecordedBy(9);
        when(queryService.findLiveAssessment(ASSESSMENT)).thenReturn(assessment);
        when(assessmentRepository.saveAndFlush(assessment)).thenReturn(assessment);
        when(queryService.toWriteResponse(assessment)).thenReturn(null);

        recommendationService.updateRecommendation(ASSESSMENT, new UpdateAssessmentDto(null, "award"));

        assertThat(assessment.getOverallRecommendation()).isEqualTo("award");
        verify(access).requireRow(PermissionCode.RECORD_UPDATE);
        verify(organisationQueryService).updateDueDiligenceStatus(ORG, OrganisationAssessmentDto.DUE_DILIGENCE_PASSED);
    }

    @Test
    @DisplayName("the assessor cannot approve their own recommendation")
    void makerChecker() {
        OrganisationAssessment assessment = assessment();
        assessment.setRecordedBy(USER);
        when(queryService.findLiveAssessment(ASSESSMENT)).thenReturn(assessment);

        assertThatThrownBy(() -> recommendationService.updateRecommendation(ASSESSMENT, new UpdateAssessmentDto(null, "award")))
                .isInstanceOf(ForbiddenException.class);
        verify(assessmentRepository, never()).saveAndFlush(any());
        verify(organisationQueryService, never()).updateDueDiligenceStatus(any(Integer.class), any());
    }

    @Test
    @DisplayName("a due-diligence check links only a document owned by its assessment")
    void markCheckObtained() {
        AssessmentDocumentCheck check = new AssessmentDocumentCheck();
        check.setId(5);
        check.setAssessmentId(ASSESSMENT);
        check.setDocumentName("Constitution");
        when(checkRepository.findByIdAndDeletedFalse(5)).thenReturn(Optional.of(check));
        when(queryService.findLiveAssessment(ASSESSMENT)).thenReturn(assessment());

        AssessmentDocumentCheckService service = new AssessmentDocumentCheckService(checkRepository, queryService,
                new AssessmentMapper(new ObjectMapper()), documentQueryService, access);
        service.markObtained(5, new UpdateAssessmentCheckDto(13, "obtained"));

        assertThat(check.getDocumentCheckStatus()).isEqualTo("obtained");
        assertThat(check.getDocumentId()).isEqualTo(13);
        verify(documentQueryService).requireUploadedDocument(13, DocumentOwnerType.ORGANISATION_ASSESSMENT, ASSESSMENT);
        verify(checkRepository).saveAndFlush(check);
    }

    @Test
    @DisplayName("assessment documents are captured against the assessment owner")
    void captureDocumentOwner() {
        when(access.requireRow(PermissionCode.RECORD_WRITE)).thenReturn(5);
        when(queryService.findLiveAssessment(ASSESSMENT)).thenReturn(assessment());
        AssessmentDocumentService service = new AssessmentDocumentService(queryService, documentCaptureService, access);

        service.addDocument(new AddAssessmentDocumentDto("organisation_assessment", ASSESSMENT,
                "REGISTRATION_CERTIFICATE", "https://files.example/doc.pdf"));

        verify(documentCaptureService).addDocument(
                new DocumentOwnerDto(DocumentOwnerType.ORGANISATION_ASSESSMENT, ASSESSMENT, null),
                5, "REGISTRATION_CERTIFICATE", "https://files.example/doc.pdf");
    }

    private static OrganisationAssessment assessment() {
        OrganisationAssessment assessment = new OrganisationAssessment();
        assessment.setId(ASSESSMENT);
        assessment.setOrganisationId(ORG);
        assessment.setInstrumentId(1);
        return assessment;
    }

    private static AssessmentCriterion criterion(final int instrumentId, final int maxScore) {
        AssessmentCriterion criterion = new AssessmentCriterion();
        criterion.setId(12);
        criterion.setInstrumentId(instrumentId);
        criterion.setMaxScore(maxScore);
        return criterion;
    }

    private static AssessmentInstrument instrument(final String scale) {
        AssessmentInstrument instrument = new AssessmentInstrument();
        instrument.setId(1);
        instrument.setScoringScale(scale);
        return instrument;
    }
}
