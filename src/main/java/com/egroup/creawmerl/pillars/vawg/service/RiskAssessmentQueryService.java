package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.dto.RiskAssessmentResponseDto;
import com.egroup.creawmerl.pillars.vawg.mapper.RiskAssessmentMapper;
import com.egroup.creawmerl.pillars.vawg.model.RiskAssessment;
import com.egroup.creawmerl.pillars.vawg.repository.RiskAssessmentRepository;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Reads a survivor's risk assessments for the app's record history. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RiskAssessmentQueryService {

    private final RiskAssessmentRepository assessmentRepository;
    private final RecordNameLookup nameLookup;
    private final RiskAssessmentMapper assessmentMapper;

    /** A page of the enrolment's assessments, in id order. */
    public PaginatedResponseDto<RiskAssessmentResponseDto> listEnrollmentAssessments(final int enrollmentId, final PagedFiltersDto paging) {
        Page<RiskAssessment> page = assessmentRepository.findByEnrollmentIdAndDeletedFalse(enrollmentId, paging.toPageable());
        RecordNamesDto names = findNames(page.getContent());
        return PaginatedResponseDto.from(page, assessment -> assessmentMapper.toDto(assessment, names));
    }

    private RecordNamesDto findNames(final List<RiskAssessment> assessments) {
        return nameLookup.findNames(assessments.stream().map(RiskAssessment::getEnrollmentId).toList(),
                assessments.stream().map(RiskAssessment::getAssessedByUserId).toList(),
                assessments.stream().map(RiskAssessment::getAssessedByProfessionalId).toList());
    }
}
