package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.dto.RiskAssessmentResponseDto;
import com.egroup.creawmerl.pillars.vawg.mapper.RiskAssessmentMapper;
import com.egroup.creawmerl.pillars.vawg.model.RiskAssessment;
import com.egroup.creawmerl.pillars.vawg.model.RiskLevel;
import com.egroup.creawmerl.pillars.vawg.repository.RiskAssessmentRepository;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RiskAssessmentQueryService: a survivor's risk assessments for the app")
class RiskAssessmentQueryServiceTest {

    @Mock private RiskAssessmentRepository assessmentRepository;
    @Mock private RecordNameLookup nameLookup;
    @Spy private RiskAssessmentMapper assessmentMapper;
    @InjectMocks private RiskAssessmentQueryService service;

    @Test
    @DisplayName("pages the enrolment's assessments in id order with the assessor's name looked up once")
    void listEnrollmentAssessments() {
        RiskAssessment assessment = new RiskAssessment();
        assessment.setId(5);
        assessment.setEnrollmentId(40);
        assessment.setAssessedByUserId(6);
        assessment.setRiskLevel(RiskLevel.HIGH);
        PageRequest pageable = PageRequest.of(1, 5, Sort.by("id"));
        when(assessmentRepository.findByEnrollmentIdAndDeletedFalse(40, pageable)).thenReturn(new PageImpl<>(List.of(assessment), pageable, 6));
        when(nameLookup.findNames(List.of(40), List.of(6), Arrays.asList((Integer) null))).thenReturn(RecordNamesDto.builder()
                .participantIds(Map.of(40, 12)).participantNames(Map.of(12, "Akinyi Otieno"))
                .userNames(Map.of(6, "Mercy Chebet")).professionalNames(Map.of()).build());

        PaginatedResponseDto<RiskAssessmentResponseDto> page = service.listEnrollmentAssessments(40, new PagedFiltersDto(2, 5, null));

        assertThat(page.items()).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(5);
            assertThat(row.getParticipantId()).isEqualTo(12);
            assertThat(row.getAssessedByName()).isEqualTo("Mercy Chebet");
        });
        assertThat(page.totalItems()).isEqualTo(6);
    }
}
