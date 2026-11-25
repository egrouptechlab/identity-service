package com.egroup.creawmerl.pillars.wros.mapper;

import com.egroup.creawmerl.pillars.wros.dto.AssessmentCheckResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.AssessmentCriterionOptionDto;
import com.egroup.creawmerl.pillars.wros.dto.AssessmentFormOptionsDto;
import com.egroup.creawmerl.pillars.wros.dto.AssessmentInstrumentOptionDto;
import com.egroup.creawmerl.pillars.wros.dto.AssessmentOrganisationOptionDto;
import com.egroup.creawmerl.pillars.wros.dto.AssessmentResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.AssessmentScoreResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentCheckDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentScoreDto;
import com.egroup.creawmerl.pillars.wros.model.AssessmentCriterion;
import com.egroup.creawmerl.pillars.wros.model.AssessmentDocumentCheck;
import com.egroup.creawmerl.pillars.wros.model.AssessmentInstrument;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessment;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessmentScore;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.participants.dto.OrganisationAssessmentDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class AssessmentMapper {

    private final ObjectMapper objectMapper;

    public OrganisationAssessment toNewAssessment(final CreateAssessmentDto dto, final int recordedBy) {
        OrganisationAssessment assessment = new OrganisationAssessment();
        assessment.setOrganisationId(dto.organisationId());
        assessment.setInstrumentId(dto.instrumentId());
        assessment.setRecordedBy(recordedBy);
        assessment.setProposedRecommendation(dto.proposedRecommendation());
        if (dto.sectionComments() != null) {
            assessment.setSectionComments(objectMapper.valueToTree(dto.sectionComments()));
        }
        return assessment;
    }

    public OrganisationAssessmentScore toNewScore(final CreateAssessmentScoreDto dto) {
        OrganisationAssessmentScore score = new OrganisationAssessmentScore();
        score.setAssessmentId(dto.assessmentId());
        score.setCriterionId(dto.criterionId());
        score.setScore(dto.score());
        return score;
    }

    public AssessmentDocumentCheck toNewCheck(final CreateAssessmentCheckDto dto) {
        AssessmentDocumentCheck check = new AssessmentDocumentCheck();
        check.setAssessmentId(dto.assessmentId());
        check.setDocumentName(dto.documentName().trim());
        check.setDocumentCheckStatus(dto.documentCheckStatus());
        return check;
    }

    public void markObtained(final AssessmentDocumentCheck check, final int documentId) {
        check.setDocumentId(documentId);
        check.setDocumentCheckStatus("obtained");
    }

    public AssessmentResponseDto toResponse(final OrganisationAssessment assessment, final OrganisationAssessmentDto organisation,
                                            final List<AssessmentScoreResponseDto> scores,
                                            final List<AssessmentCheckResponseDto> checks,
                                            final List<DocumentResponseDto> documents) {
        return AssessmentResponseDto.builder()
                .id(assessment.getId())
                .createdAt(assessment.getCreatedAt())
                .updatedAt(assessment.getUpdatedAt())
                .status(assessment.getStatus())
                .statusDescription(assessment.getStatusDescription())
                .deleted(assessment.isDeleted())
                .organisationId(assessment.getOrganisationId())
                .instrumentId(assessment.getInstrumentId())
                .donorId(assessment.getDonorId())
                .respondentNames(assessment.getRespondentNames())
                .sectionComments(assessment.getSectionComments())
                .proposedRecommendation(assessment.getProposedRecommendation())
                .overallRecommendation(assessment.getOverallRecommendation())
                .recordedBy(assessment.getRecordedBy())
                .organisationName(organisation == null ? null : organisation.name())
                .organisationDueDiligence(organisation == null ? null : organisation.dueDiligenceStatus())
                .scores(scores)
                .checks(checks)
                .documents(documents)
                .build();
    }

    public AssessmentScoreResponseDto toScoreResponse(final OrganisationAssessmentScore score,
                                                      final AssessmentCriterion criterion) {
        return AssessmentScoreResponseDto.builder()
                .id(score.getId())
                .createdAt(score.getCreatedAt())
                .updatedAt(score.getUpdatedAt())
                .status(score.getStatus())
                .statusDescription(score.getStatusDescription())
                .deleted(score.isDeleted())
                .assessmentId(score.getAssessmentId())
                .criterionId(score.getCriterionId())
                .score(score.getScore())
                .notes(score.getNotes())
                .criterionLabel(criterion == null ? null : criterion.getLabel())
                .criterionMax(criterion == null ? null : criterion.getMaxScore())
                .build();
    }

    public AssessmentCheckResponseDto toCheckResponse(final AssessmentDocumentCheck check) {
        return AssessmentCheckResponseDto.builder()
                .id(check.getId())
                .createdAt(check.getCreatedAt())
                .updatedAt(check.getUpdatedAt())
                .status(check.getStatus())
                .statusDescription(check.getStatusDescription())
                .deleted(check.isDeleted())
                .assessmentId(check.getAssessmentId())
                .documentName(check.getDocumentName())
                .documentCheckStatus(check.getDocumentCheckStatus())
                .documentId(check.getDocumentId())
                .notes(check.getNotes())
                .build();
    }

    public AssessmentFormOptionsDto toFormOptions(final List<OrganisationAssessmentDto> organisations,
                                                  final List<AssessmentInstrument> instruments,
                                                  final Map<Integer, List<AssessmentCriterion>> criteriaByInstrument) {
        return new AssessmentFormOptionsDto(
                organisations.stream().map(organisation -> new AssessmentOrganisationOptionDto(organisation.id(), organisation.name())).toList(),
                instruments.stream().map(instrument -> new AssessmentInstrumentOptionDto(instrument.getId(), instrument.getName(),
                        criteriaByInstrument.getOrDefault(instrument.getId(), List.of()).stream()
                                .map(criterion -> new AssessmentCriterionOptionDto(criterion.getId(), criterion.getLabel(), criterion.getMaxScore()))
                                .toList()))
                        .toList());
    }
}
