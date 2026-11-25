package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationFiltersDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationIncludesDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationNamesDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationPageResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantAwardResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantDisbursementResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantSignoffEventDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantSignoffsResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationMapper;
import com.egroup.creawmerl.pillars.wee.mapper.GrantAwardMapper;
import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantAward;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantAwardRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantDisbursementRepository;
import com.egroup.creawmerl.pillars.wee.dto.GrantReportResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantReportMapper;
import com.egroup.creawmerl.pillars.wee.repository.GrantReportRepository;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.Includes;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.egroup.creawmerl.shared.util.CollectionUtils.distinctNonNullValues;
import static com.egroup.creawmerl.shared.util.MapUtils.getOrNull;

/** Reads grant applications: the list with its status counts, one application with its includes, and its sign-offs. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GrantApplicationQueryService {

    private static final Set<String> INCLUDES = Set.of("award", "disbursements", "reports", "documents");
    /** The step each sign-off route takes, by the end of its route template, for the history. */
    private static final Map<String, String> STEP_EVENTS = Map.of("/prepare", "PREPARED", "/review", "REVIEWED",
            "/approve", "APPROVED", "/decline", "DECLINED", "/send-back", "SENT_BACK");

    private final WeeGrantApplicationRepository applicationRepository;
    private final WeeGrantAwardRepository awardRepository;
    private final WeeGrantDisbursementRepository disbursementRepository;
    private final GrantReportRepository reportRepository;
    private final ProjectService projectService;
    private final ParticipantDirectoryService participantDirectory;
    private final UserDirectoryService userDirectoryService;
    private final DocumentQueryService documentQueryService;
    private final AuditLogService auditLogService;
    private final GrantAccess access;
    private final GrantApplicationMapper applicationMapper;
    private final GrantAwardMapper awardMapper;
    private final GrantReportMapper reportMapper;

    /** A page of applications, filtered, in id order, with the status counts when {@code facet=status}; 422 for another facet. */
    public GrantApplicationPageResponseDto listApplications(final GrantApplicationFiltersDto filters) {
        boolean countStatuses = wantsStatusFacet(filters.getFacet());
        Page<WeeGrantApplication> page = applicationRepository.findWithFilters(filters, filters.toPageable());
        List<WeeGrantApplication> applications = page.getContent();
        GrantApplicationNamesDto names = findNames(applications);
        Map<Integer, Integer> awardIds = awardRepository.findByApplicationIdInAndDeletedFalse(
                applications.stream().map(WeeGrantApplication::getId).toList()).stream()
                .collect(Collectors.toMap(WeeGrantAward::getApplicationId, WeeGrantAward::getId));
        return GrantApplicationPageResponseDto.builder()
                .items(applications.stream().map(application -> applicationMapper.toDto(application, names,
                        awardIds.get(application.getId()), GrantApplicationIncludesDto.NONE)).toList())
                .page(page.getNumber() + 1)
                .pageSize(page.getSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .facets(countStatuses ? Map.of(GrantApplicationFiltersDto.STATUS_FACET, countByStatus(filters.getProjectId())) : null)
                .build();
    }

    /** One application with what {@code include} asks for (award, disbursements, reports, documents); 404 when missing; 422 for another include. */
    public GrantApplicationResponseDto getApplication(final int applicationId, final String include) {
        Set<String> included = Includes.parse(include, INCLUDES);
        WeeGrantApplication application = findApplication(applicationId);
        WeeGrantAward award = awardRepository.findByApplicationIdAndDeletedFalse(applicationId).orElse(null);
        GrantApplicationIncludesDto includes = new GrantApplicationIncludesDto(
                included.contains("award") && award != null ? toAwardDto(award) : null,
                included.contains("disbursements") ? listDisbursements(award) : null,
                included.contains("reports") ? listReports(award) : null,
                included.contains("documents") ? listDocuments(application) : null);
        return applicationMapper.toDto(application, findNames(List.of(application)), award == null ? null : award.getId(), includes);
    }

    /** Who prepared, reviewed and approved the application, and every step in order from the audit log; 404 when missing. */
    public GrantSignoffsResponseDto getSignoffs(final int applicationId) {
        WeeGrantApplication application = findApplication(applicationId);
        Map<Integer, String> names = userDirectoryService.findFullNames(Stream.of(application.getPreparedBy(),
                application.getReviewedBy(), application.getApprovedBy()).filter(Objects::nonNull).toList());
        List<GrantSignoffEventDto> history = auditLogService.listHistory(WeeGrantApplication.TABLE, applicationId).stream()
                .map(GrantApplicationQueryService::toSignoffEvent)
                .filter(Objects::nonNull)
                .toList();
        return new GrantSignoffsResponseDto(getOrNull(names, application.getPreparedBy()), getOrNull(names, application.getReviewedBy()),
                getOrNull(names, application.getApprovedBy()), history);
    }

    /** The award of the enrolment's approved application, which its BDS visits follow up. */
    public Optional<Integer> findAwardIdOfEnrollment(final int enrollmentId) {
        return awardRepository.findAwardIdOfEnrollment(enrollmentId);
    }

    /** An application that isn't deleted, or 404. */
    WeeGrantApplication findApplication(final int applicationId) {
        return applicationRepository.findByIdAndDeletedFalse(applicationId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** One application as the portal reads it; also what its writes return. */
    GrantApplicationResponseDto toResponseDto(final WeeGrantApplication application) {
        Integer awardId = awardRepository.findByApplicationIdAndDeletedFalse(application.getId()).map(WeeGrantAward::getId).orElse(null);
        return applicationMapper.toDto(application, findNames(List.of(application)), awardId, GrantApplicationIncludesDto.NONE);
    }

    GrantAwardResponseDto toAwardDto(final WeeGrantAward award) {
        return awardMapper.toDto(award, disbursementRepository.sumPaid(award.getId()));
    }

    private List<GrantDisbursementResponseDto> listDisbursements(final WeeGrantAward award) {
        return award == null ? List.of() : disbursementRepository.findByGrantIdAndDeletedFalseOrderByIdAsc(award.getId()).stream()
                .map(awardMapper::toDto).toList();
    }

    private List<GrantReportResponseDto> listReports(final WeeGrantAward award) {
        return award == null ? List.of() : reportRepository.findByGrantAwardIdAndDeletedFalseOrderByDueDateAscIdAsc(award.getId()).stream()
                .map(reportMapper::toDto).toList();
    }

    private List<DocumentResponseDto> listDocuments(final WeeGrantApplication application) {
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.GRANT_APPLICATION, application.getId(), application.getParticipantId());
        return documentQueryService.listDocuments(owner, access.findWeePillarId());
    }

    private GrantApplicationNamesDto findNames(final List<WeeGrantApplication> applications) {
        return new GrantApplicationNamesDto(
                projectService.findSnapshots(distinctNonNullValues(applications, WeeGrantApplication::getProjectId)),
                participantDirectory.findParticipantNames(distinctNonNullValues(applications, WeeGrantApplication::getParticipantId)),
                participantDirectory.findOrganisationNames(distinctNonNullValues(applications, WeeGrantApplication::getOrganisationId)));
    }

    /** Every status with its count, zero included. */
    private Map<String, Long> countByStatus(final Integer projectId) {
        Map<String, Long> counts = new LinkedHashMap<>();
        Arrays.stream(GrantApplicationStatus.values()).forEach(status -> counts.put(status.name(), 0L));
        for (Object[] row : applicationRepository.countByStatus(projectId)) {
            counts.put((String) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static boolean wantsStatusFacet(final String facet) {
        if (facet == null || facet.isBlank()) return false;
        if (!GrantApplicationFiltersDto.STATUS_FACET.equals(facet.trim())) {
            throw ValidationException.field("facet", "Use status.");
        }
        return true;
    }

    /** A step from an audit entry: the creation, or a sign-off route; {@code null} for any other change. */
    private static GrantSignoffEventDto toSignoffEvent(final AuditLogResponseDto entry) {
        String event = "CREATE".equals(entry.getAction()) ? "CREATED" : STEP_EVENTS.entrySet().stream()
                .filter(step -> entry.getEndpoint() != null && entry.getEndpoint().endsWith(step.getKey()))
                .map(Map.Entry::getValue).findFirst().orElse(null);
        return event == null ? null : new GrantSignoffEventDto(event, entry.getPerformedByName(), entry.getPerformedAt());
    }
}
