package com.egroup.creawmerl.pillars.vawg.mapper;

import com.egroup.creawmerl.pillars.vawg.dto.CreateRiskAssessmentDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.dto.RiskAssessmentResponseDto;
import com.egroup.creawmerl.pillars.vawg.model.RiskAssessment;
import org.springframework.stereotype.Component;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Builds risk assessment rows from the app's form and converts them to the assessment it reads. */
@Component
public class RiskAssessmentMapper {

    public RiskAssessment toNewAssessment(final CreateRiskAssessmentDto dto) {
        RiskAssessment assessment = new RiskAssessment();
        assessment.setEnrollmentId(dto.getEnrollmentId());
        assessment.setClientId(dto.getClientId().toString());
        assessment.setAssessmentDate(dto.getAssessmentDate());
        assessment.setAssessedByUserId(dto.getAssessedByUserId());
        assessment.setAssessedByProfessionalId(dto.getAssessedByProfessionalId());
        assessment.setAssessedByName(trimToNull(dto.getAssessedByName()));
        assessment.setRiskLevel(dto.getRiskLevel());
        assessment.setRiskFactors(dto.getRiskFactors().stream().distinct().toList());
        assessment.setInImmediateDanger(Boolean.TRUE.equals(dto.getInImmediateDanger()));
        assessment.setSafeToReturnHome(dto.getSafeToReturnHome());
        assessment.setSafetyPlan(trimToNull(dto.getSafetyPlan()));
        return assessment;
    }

    public RiskAssessmentResponseDto toDto(final RiskAssessment assessment, final RecordNamesDto names) {
        return RiskAssessmentResponseDto.builder()
                .id(assessment.getId())
                .createdAt(assessment.getCreatedAt())
                .updatedAt(assessment.getUpdatedAt())
                .status(assessment.getStatus())
                .enrollmentId(assessment.getEnrollmentId())
                .participantId(names.participantOf(assessment.getEnrollmentId()))
                .participantName(names.participantNameOf(assessment.getEnrollmentId()))
                .clientId(assessment.getClientId())
                .assessmentDate(assessment.getAssessmentDate())
                .assessedByUserId(assessment.getAssessedByUserId())
                .assessedByProfessionalId(assessment.getAssessedByProfessionalId())
                .assessedByName(names.personName(assessment.getAssessedByUserId(), assessment.getAssessedByProfessionalId(), assessment.getAssessedByName()))
                .assessedByKind(RecordNamesDto.personKind(assessment.getAssessedByUserId(), assessment.getAssessedByProfessionalId()))
                .riskLevel(assessment.getRiskLevel())
                .riskFactors(assessment.getRiskFactors())
                .inImmediateDanger(assessment.isInImmediateDanger())
                .safeToReturnHome(assessment.getSafeToReturnHome())
                .safetyPlan(assessment.getSafetyPlan())
                .build();
    }
}
