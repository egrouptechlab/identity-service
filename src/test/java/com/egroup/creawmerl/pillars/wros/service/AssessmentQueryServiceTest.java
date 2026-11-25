package com.egroup.creawmerl.pillars.wros.service;

import com.egroup.creawmerl.pillars.wros.mapper.AssessmentMapper;
import com.egroup.creawmerl.pillars.wros.model.AssessmentInstrument;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessment;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentCriterionRepository;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentDocumentCheckRepository;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentInstrumentRepository;
import com.egroup.creawmerl.pillars.wros.repository.OrganisationAssessmentRepository;
import com.egroup.creawmerl.pillars.wros.repository.OrganisationAssessmentScoreRepository;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.participants.dto.OrganisationAssessmentDto;
import com.egroup.creawmerl.platform.participants.service.organisation.OrganisationQueryService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WRO assessment queries")
class AssessmentQueryServiceTest {

    @Mock private OrganisationAssessmentRepository assessmentRepository;
    @Mock private AssessmentInstrumentRepository instrumentRepository;
    @Mock private AssessmentCriterionRepository criterionRepository;
    @Mock private OrganisationAssessmentScoreRepository scoreRepository;
    @Mock private AssessmentDocumentCheckRepository checkRepository;
    @Mock private OrganisationQueryService organisationQueryService;
    @Mock private DocumentQueryService documentQueryService;
    @Mock private WrosAccess access;

    private AssessmentQueryService queryService;

    @BeforeEach
    void setUp() {
        queryService = new AssessmentQueryService(assessmentRepository, instrumentRepository, criterionRepository,
                scoreRepository, checkRepository, organisationQueryService, documentQueryService,
                new AssessmentMapper(new ObjectMapper()), access);
    }

    @Test
    @DisplayName("search narrows assessments through their owning WRO organisation")
    void searchByOrganisation() {
        FiltersDto filters = new FiltersDto(1, 20, "Network", "ACTIVE");
        OrganisationAssessment assessment = assessment();
        when(access.canAccess(PermissionCode.RECORD_READ)).thenReturn(true);
        when(organisationQueryService.findAssessmentOrganisationIdsMatching("%network%")).thenReturn(Set.of(3));
        when(assessmentRepository.findWithFilters(eq(filters), eq(false), eq(Set.of(3)), any()))
                .thenReturn(new PageImpl<>(List.of(assessment), filters.toPageable(), 1));
        when(organisationQueryService.findForAssessments(List.of(3)))
                .thenReturn(Map.of(3, new OrganisationAssessmentDto(3, "Hope Network", "IN_PROGRESS")));

        var page = queryService.listAssessments(filters, "scores,checks");

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().getFirst().getOrganisationName()).isEqualTo("Hope Network");
        assertThat(page.items().getFirst().getScores()).isEmpty();
        assertThat(page.items().getFirst().getChecks()).isEmpty();
        verify(scoreRepository).findByAssessmentIdInAndDeletedFalseOrderById(List.of(7));
        verify(checkRepository).findByAssessmentIdInAndDeletedFalseOrderById(List.of(7));
    }

    @Test
    @DisplayName("a reader without WRO pillar scope gets an empty list rather than another pillar's assessments")
    void noWrosScopeGetsEmptyList() {
        var page = queryService.listAssessments(new FiltersDto(null, null, null, null), null);

        assertThat(page.items()).isEmpty();
        assertThat(page.totalItems()).isZero();
        verifyNoInteractions(assessmentRepository, organisationQueryService);
    }

    @Test
    @DisplayName("unsupported includes fail before querying assessment rows")
    void invalidIncludes() {
        assertThatThrownBy(() -> queryService.listAssessments(new FiltersDto(null, null, null, null), "documents"))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(assessmentRepository);
    }

    @Test
    @DisplayName("a WRO assessment outside the caller's pillar scope is indistinguishable from a missing row")
    void inaccessibleDetailIsNotFound() {
        when(assessmentRepository.findByIdAndDeletedFalse(7)).thenReturn(Optional.of(assessment()));
        doThrow(new NotFoundException("Not found")).when(access).requireRow(PermissionCode.RECORD_READ);

        assertThatThrownBy(() -> queryService.getAssessment(7, null)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(organisationQueryService, documentQueryService);
    }

    @Test
    @DisplayName("form options contain only active instruments and their active criteria")
    void formOptions() {
        AssessmentInstrument instrument = new AssessmentInstrument();
        instrument.setId(1);
        instrument.setName("Capacity");
        when(instrumentRepository.findByDeletedFalseAndStatusOrderById("ACTIVE")).thenReturn(List.of(instrument));
        when(criterionRepository.findByInstrumentIdAndDeletedFalseAndStatusOrderBySortOrderAscIdAsc(1, "ACTIVE"))
                .thenReturn(List.of());
        when(organisationQueryService.listForAssessments())
                .thenReturn(List.of(new OrganisationAssessmentDto(3, "Hope Network", "NOT_STARTED")));

        var options = queryService.getFormOptions();

        assertThat(options.organisations()).extracting("name").containsExactly("Hope Network");
        assertThat(options.instruments()).extracting("name").containsExactly("Capacity");
        assertThat(options.instruments().getFirst().criteria()).isEmpty();
        verify(access).require(PermissionCode.RECORD_READ);
        verify(scoreRepository, never()).findByAssessmentIdInAndDeletedFalseOrderById(any());
    }

    private static OrganisationAssessment assessment() {
        OrganisationAssessment assessment = new OrganisationAssessment();
        assessment.setId(7);
        assessment.setOrganisationId(3);
        assessment.setInstrumentId(1);
        return assessment;
    }
}
