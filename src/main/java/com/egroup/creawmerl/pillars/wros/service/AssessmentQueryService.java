package com.egroup.creawmerl.pillars.wros.service;

import com.egroup.creawmerl.pillars.wros.dto.AssessmentCheckResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.AssessmentFormOptionsDto;
import com.egroup.creawmerl.pillars.wros.dto.AssessmentResponseDto;
import com.egroup.creawmerl.pillars.wros.dto.AssessmentScoreResponseDto;
import com.egroup.creawmerl.pillars.wros.mapper.AssessmentMapper;
import com.egroup.creawmerl.pillars.wros.model.AssessmentCriterion;
import com.egroup.creawmerl.pillars.wros.model.AssessmentDocumentCheck;
import com.egroup.creawmerl.pillars.wros.model.AssessmentInstrument;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessment;
import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessmentScore;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentCriterionRepository;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentDocumentCheckRepository;
import com.egroup.creawmerl.pillars.wros.repository.AssessmentInstrumentRepository;
import com.egroup.creawmerl.pillars.wros.repository.OrganisationAssessmentRepository;
import com.egroup.creawmerl.pillars.wros.repository.OrganisationAssessmentScoreRepository;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.participants.dto.OrganisationAssessmentDto;
import com.egroup.creawmerl.platform.participants.service.organisation.OrganisationQueryService;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AssessmentQueryService {

    private static final Set<Integer> NO_ORGANISATIONS = Set.of(0);
    private static final Set<String> LIST_INCLUDES = Set.of("scores", "checks");
    private static final Set<String> DETAIL_INCLUDES = Set.of("scores", "checks", "documents");

    private final OrganisationAssessmentRepository assessmentRepository;
    private final AssessmentInstrumentRepository instrumentRepository;
    private final AssessmentCriterionRepository criterionRepository;
    private final OrganisationAssessmentScoreRepository scoreRepository;
    private final AssessmentDocumentCheckRepository checkRepository;
    private final OrganisationQueryService organisationQueryService;
    private final DocumentQueryService documentQueryService;
    private final AssessmentMapper assessmentMapper;
    private final WrosAccess access;

    public PaginatedResponseDto<AssessmentResponseDto> listAssessments(final FiltersDto filters, final String include) {
        Set<String> includes = parseIncludes(include, LIST_INCLUDES);
        if (!access.canAccess(PermissionCode.RECORD_READ)) {
            return PaginatedResponseDto.of(List.of(), filters.getPage(), filters.getPageSize());
        }
        boolean anyOrganisation = filters.getSearch() == null;
        Collection<Integer> organisationIds = anyOrganisation ? NO_ORGANISATIONS
                : organisationQueryService.findAssessmentOrganisationIdsMatching(filters.searchPattern());
        Page<OrganisationAssessment> page = assessmentRepository.findWithFilters(filters, anyOrganisation,
                organisationIds.isEmpty() ? NO_ORGANISATIONS : organisationIds, filters.toPageable());
        List<OrganisationAssessment> assessments = page.getContent();
        Map<Integer, OrganisationAssessmentDto> organisations = findOrganisations(assessments);
        Map<Integer, List<AssessmentScoreResponseDto>> scores = includes.contains("scores") ? findScores(assessments) : Map.of();
        Map<Integer, List<AssessmentCheckResponseDto>> checks = includes.contains("checks") ? findChecks(assessments) : Map.of();
        return PaginatedResponseDto.from(page, assessment -> assessmentMapper.toResponse(assessment,
                requireOrganisation(assessment, organisations),
                includes.contains("scores") ? scores.getOrDefault(assessment.getId(), List.of()) : null,
                includes.contains("checks") ? checks.getOrDefault(assessment.getId(), List.of()) : null, null));
    }

    public AssessmentResponseDto getAssessment(final int assessmentId, final String include) {
        Set<String> includes = parseIncludes(include, DETAIL_INCLUDES);
        OrganisationAssessment assessment = findLiveAssessment(assessmentId);
        access.requireRow(PermissionCode.RECORD_READ);
        OrganisationAssessmentDto organisation = requireOrganisation(assessment,
                findOrganisations(List.of(assessment)));
        List<AssessmentScoreResponseDto> scores = includes.contains("scores")
                ? findScores(List.of(assessment)).getOrDefault(assessmentId, List.of()) : null;
        List<AssessmentCheckResponseDto> checks = includes.contains("checks")
                ? findChecks(List.of(assessment)).getOrDefault(assessmentId, List.of()) : null;
        List<DocumentResponseDto> documents = includes.contains("documents")
                ? documentQueryService.listDocuments(documentOwner(assessment), access.findPillarId()) : null;
        return assessmentMapper.toResponse(assessment, organisation, scores, checks, documents);
    }

    public AssessmentFormOptionsDto getFormOptions() {
        access.require(PermissionCode.RECORD_READ);
        List<AssessmentInstrument> instruments = instrumentRepository.findByDeletedFalseAndStatusOrderById("ACTIVE");
        Map<Integer, List<AssessmentCriterion>> criteria = instruments.stream().collect(Collectors.toMap(
                AssessmentInstrument::getId,
                instrument -> criterionRepository.findByInstrumentIdAndDeletedFalseAndStatusOrderBySortOrderAscIdAsc(instrument.getId(), "ACTIVE")));
        return assessmentMapper.toFormOptions(organisationQueryService.listForAssessments(), instruments, criteria);
    }

    AssessmentResponseDto toWriteResponse(final OrganisationAssessment assessment) {
        return assessmentMapper.toResponse(assessment, requireOrganisation(assessment,
                findOrganisations(List.of(assessment))), null, null, null);
    }

    OrganisationAssessment findLiveAssessment(final int assessmentId) {
        return assessmentRepository.findByIdAndDeletedFalse(assessmentId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    DocumentOwnerDto documentOwner(final OrganisationAssessment assessment) {
        return new DocumentOwnerDto(DocumentOwnerType.ORGANISATION_ASSESSMENT, assessment.getId(), null);
    }

    private Map<Integer, OrganisationAssessmentDto> findOrganisations(final List<OrganisationAssessment> assessments) {
        List<Integer> ids = assessments.stream().map(OrganisationAssessment::getOrganisationId).distinct().toList();
        return ids.isEmpty() ? Map.of() : organisationQueryService.findForAssessments(ids);
    }

    private OrganisationAssessmentDto requireOrganisation(final OrganisationAssessment assessment,
                                                           final Map<Integer, OrganisationAssessmentDto> organisations) {
        OrganisationAssessmentDto organisation = organisations.get(assessment.getOrganisationId());
        if (organisation == null) throw new NotFoundException(UserMessages.NOT_FOUND);
        return organisation;
    }

    private Map<Integer, List<AssessmentScoreResponseDto>> findScores(final List<OrganisationAssessment> assessments) {
        if (assessments.isEmpty()) return Map.of();
        List<OrganisationAssessmentScore> rows = scoreRepository.findByAssessmentIdInAndDeletedFalseOrderById(
                assessments.stream().map(OrganisationAssessment::getId).toList());
        Map<Integer, AssessmentCriterion> criteria = criterionRepository.findAllById(rows.stream()
                        .map(OrganisationAssessmentScore::getCriterionId).distinct().toList()).stream()
                .collect(Collectors.toMap(AssessmentCriterion::getId, criterion -> criterion));
        return rows.stream().collect(Collectors.groupingBy(OrganisationAssessmentScore::getAssessmentId,
                Collectors.mapping(score -> assessmentMapper.toScoreResponse(score, criteria.get(score.getCriterionId())), Collectors.toList())));
    }

    private Map<Integer, List<AssessmentCheckResponseDto>> findChecks(final List<OrganisationAssessment> assessments) {
        if (assessments.isEmpty()) return Map.of();
        List<AssessmentDocumentCheck> rows = checkRepository.findByAssessmentIdInAndDeletedFalseOrderById(
                assessments.stream().map(OrganisationAssessment::getId).toList());
        return rows.stream().collect(Collectors.groupingBy(AssessmentDocumentCheck::getAssessmentId,
                Collectors.mapping(assessmentMapper::toCheckResponse, Collectors.toList())));
    }

    private static Set<String> parseIncludes(final String include, final Set<String> allowed) {
        String normalized = trimToNull(include);
        if (normalized == null) return Set.of();
        Set<String> includes = List.of(normalized.split(",")).stream().map(String::trim).collect(Collectors.toSet());
        if (!allowed.containsAll(includes) || includes.contains("")) {
            throw ValidationException.field("include", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        return includes;
    }
}
