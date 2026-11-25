package com.egroup.creawmerl.reporting.service.project;

import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.projects.service.DonorService;
import com.egroup.creawmerl.platform.projects.dto.CreateProjectDto;
import com.egroup.creawmerl.reporting.dto.ProjectResponseDto;
import com.egroup.creawmerl.platform.projects.dto.UpdateProjectDto;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.TextUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.wee.service.ProjectGrantMetricsService;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates, updates and retires projects while preserving their reference rules. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ProjectUpdateService {

    private final ProjectService projectRepository;
    private final ProjectReadService projectReadService;
    private final ReportAccess access;
    private final PillarService pillarService;
    private final DonorService donorQueryService;
    private final ProjectGrantMetricsService grantMetricsService;

    @Auditable
    public ProjectResponseDto createProject(final CreateProjectDto request) {
        validatePillar(request.getPillarId());
        access.requireForNew(PermissionCode.REPORT_WRITE, request.getPillarId());
        validateDonor(request.getDonorId());
        validateDates(request.getStartDate(), request.getEndDate());
        String name = requiredName(request.getName());
        if (projectRepository.existsByPillarIdAndNameIgnoreCase(request.getPillarId(), name)) {
            throw duplicateName();
        }

        ProjectSnapshotDto project = new ProjectSnapshotDto();
        project.setPillarId(request.getPillarId());
        project.setName(name);
        project.setDonorId(request.getDonorId());
        project.setStartDate(request.getStartDate());
        project.setEndDate(request.getEndDate());
        project.setNotes(TextUtils.trimToNull(request.getNotes()));
        ProjectSnapshotDto saved = projectRepository.saveAndFlush(project);
        log.info("[PROJECT][Create] project created: projectId={}, pillarId={}, donorId={}", saved.getId(), saved.getPillarId(), saved.getDonorId());
        return projectReadService.toResponse(saved);
    }

    @Auditable(payloadIndex = 1)
    public ProjectResponseDto updateProject(final Integer id, final UpdateProjectDto request) {
        ProjectSnapshotDto project = projectRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        access.require(PermissionCode.REPORT_UPDATE, project.getPillarId());

        validateUpdateMode(request);
        updateProjectDetails(project, request);
        updateProjectStatus(project, request);
        validateDates(project.getStartDate(), project.getEndDate());
        ProjectSnapshotDto saved = projectRepository.saveAndFlush(project);
        log.info("[PROJECT][Update] project updated: projectId={}, status={}", id, saved.getStatus());
        return projectReadService.toResponse(saved);
    }

    /** Soft-deletes a project; 404 outside the caller's pillars, 422 while grant applications use it. Projects aren't restored. */
    @Auditable(payloadIndex = -1)
    public ProjectResponseDto deleteProject(final Integer id) {
        ProjectSnapshotDto project = projectRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        access.require(PermissionCode.REPORT_DELETE, project.getPillarId());
        if (grantMetricsService.hasGrantApplications(project.getId())) {
            throw ValidationException.field("id", "Projects with grant applications can't be deleted.");
        }
        project.setDeleted(true);
        ProjectSnapshotDto saved = projectRepository.saveAndFlush(project);
        log.info("[PROJECT][Delete] project deleted: projectId={}, pillarId={}", id, project.getPillarId());
        return projectReadService.toResponse(saved);
    }

    private static void validateUpdateMode(final UpdateProjectDto request) {
        boolean hasFields = request.getName() != null || request.getPillarId() != null || request.getDonorId() != null
                || request.getStartDate() != null || request.getEndDate() != null || request.getNotes() != null;
        if (hasFields && (request.getStatus() != null || request.getStatusDescription() != null)) {
            throw ValidationException.field("status", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        if (!hasFields && request.getStatus() == null) {
            throw ValidationException.field("name", UserMessages.VALUE_REQUIRED);
        }
    }

    private void updateProjectDetails(final ProjectSnapshotDto project, final UpdateProjectDto request) {
        if (request.getPillarId() != null) {
            validatePillar(request.getPillarId());
            access.requireForNew(PermissionCode.REPORT_WRITE, request.getPillarId());
            project.setPillarId(request.getPillarId());
        }
        if (request.getName() != null) {
            project.setName(requiredName(request.getName()));
        }
        if ((request.getPillarId() != null || request.getName() != null)
                && projectRepository.existsByPillarIdAndNameIgnoreCaseAndIdNot(
                        project.getPillarId(), project.getName(), project.getId())) {
            throw duplicateName();
        }
        if (request.getDonorId() != null) {
            validateDonor(request.getDonorId());
            project.setDonorId(request.getDonorId());
        }
        if (request.getStartDate() != null) project.setStartDate(request.getStartDate());
        if (request.getEndDate() != null) project.setEndDate(request.getEndDate());
        if (request.getNotes() != null) project.setNotes(TextUtils.trimToNull(request.getNotes()));
    }

    private static void updateProjectStatus(final ProjectSnapshotDto project, final UpdateProjectDto request) {
        if (request.getStatus() != null) {
            if (!RecordStatus.ACTIVE.name().equals(request.getStatus()) && !RecordStatus.INACTIVE.name().equals(request.getStatus())) {
                throw ValidationException.field("status", UserMessages.NOT_AN_ALLOWED_VALUE);
            }
            project.setStatus(request.getStatus());
            if (request.getStatusDescription() != null) {
                project.setStatusDescription(TextUtils.trimToNull(request.getStatusDescription()));
            }
        } else if (request.getStatusDescription() != null) {
            throw ValidationException.field("statusDescription", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
    }

    private void validatePillar(final Integer pillarId) {
        if (!pillarService.isActive(pillarId)) {
            throw ValidationException.field("pillarId", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
    }

    private void validateDonor(final Integer donorId) {
        if (donorId != null) donorQueryService.getDonor(donorId);
    }

    private static void validateDates(final java.time.LocalDate startDate, final java.time.LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw ValidationException.field("endDate", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
    }

    private static String requiredName(final String name) {
        String value = TextUtils.trimToNull(name);
        if (value == null) throw ValidationException.field("name", UserMessages.NAME_REQUIRED);
        return value;
    }

    private static ValidationException duplicateName() {
        return ValidationException.duplicate("name", "A project with this name already exists in the pillar.");
    }
}
