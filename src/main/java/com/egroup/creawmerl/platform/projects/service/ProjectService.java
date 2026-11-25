package com.egroup.creawmerl.platform.projects.service;

import com.egroup.creawmerl.platform.projects.model.Project;
import com.egroup.creawmerl.platform.projects.repository.ProjectRepository;
import com.egroup.creawmerl.shared.model.RecordStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.List;
import com.egroup.creawmerl.platform.projects.dto.ProjectFiltersDto;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.platform.projects.mapper.ProjectMapper;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import static com.egroup.creawmerl.shared.lookup.LookupRules.numbered;

/** Read access to projects for other modules: a pillar's default project, a project's pillar, and names. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMapper projectMapper;

    public Optional<ProjectSnapshotDto> findByIdAndDeletedFalse(final Integer id) {
        return projectRepository.findByIdAndDeletedFalse(id).map(projectMapper::toDto);
    }

    public ProjectSnapshotDto getProject(final Integer id) {
        return findByIdAndDeletedFalse(id).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    public ProjectSnapshotDto getActiveProject(final Integer id) {
        return findByIdAndDeletedFalse(id).filter(ProjectSnapshotDto::isActive)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** Projects matching {@code filters} in {@code pillarIds} (every pillar when {@code allPillars}). */
    public Page<ProjectSnapshotDto> findWithFilters(final ProjectFiltersDto filters, final boolean allPillars,
                                                    final Collection<Integer> pillarIds, final Pageable pageable) {
        Collection<Integer> pillars = pillarIds.isEmpty() ? Set.of(0) : pillarIds;
        return projectRepository.findWithFilters(filters, allPillars, pillars, pageable).map(projectMapper::toDto);
    }

    public List<ProjectSnapshotDto> findByDeletedFalse() {
        return projectRepository.findByDeletedFalse().stream().map(projectMapper::toDto).toList();
    }

    public List<ProjectSnapshotDto> findByDeletedFalseAndPillarId(final Integer pillarId) {
        return projectRepository.findByDeletedFalseAndPillarId(pillarId).stream().map(projectMapper::toDto).toList();
    }

    public List<ProjectSnapshotDto> findByDonorIdInAndDeletedFalseOrderByNameAscIdAsc(final List<Integer> donorIds) {
        return projectRepository.findByDonorIdInAndDeletedFalseOrderByNameAscIdAsc(donorIds).stream()
                .map(projectMapper::toDto).toList();
    }

    public boolean existsByDonorIdAndDeletedFalse(final Integer donorId) {
        return projectRepository.existsByDonorIdAndDeletedFalse(donorId);
    }

    public boolean existsByPillarIdAndNameIgnoreCase(final Integer pillarId, final String name) {
        return projectRepository.existsByPillarIdAndNameIgnoreCase(pillarId, name);
    }

    public boolean existsByPillarIdAndNameIgnoreCaseAndIdNot(final Integer pillarId, final String name, final Integer id) {
        return projectRepository.existsByPillarIdAndNameIgnoreCaseAndIdNot(pillarId, name, id);
    }

    /** Persists the reporting workflow's validated changes without exposing project entities. */
    @Transactional
    public ProjectSnapshotDto saveAndFlush(final ProjectSnapshotDto changes) {
        Project project = changes.getId() == null ? new Project()
                : projectRepository.findByIdAndDeletedFalse(changes.getId())
                        .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        project.setPillarId(changes.getPillarId());
        project.setName(changes.getName());
        project.setDonorId(changes.getDonorId());
        project.setStartDate(changes.getStartDate());
        project.setEndDate(changes.getEndDate());
        project.setNotes(changes.getNotes());
        if (changes.getStatus() != null) project.setStatus(changes.getStatus());
        project.setStatusDescription(changes.getStatusDescription());
        project.setDeleted(changes.isDeleted());
        return projectMapper.toDto(projectRepository.saveAndFlush(project));
    }

    /** The {@code PROJECT} options in {@code /references}: every project that isn't deleted, by name. */
    public List<ReferenceListItemResponseDto> listOptions() {
        return numbered(projectRepository.findByDeletedFalseOrderByNameAscIdAsc(), projectMapper::toListItemDto);
    }

    /** The pillar's oldest active project, where internal referrals go by default. */
    public Optional<Integer> findDefaultProjectId(final int pillarId) {
        return projectRepository.findFirstByPillarIdAndStatusAndDeletedFalseOrderByIdAsc(pillarId, RecordStatus.ACTIVE.name()).map(Project::getId);
    }

    /** Whether the project is active and belongs to the pillar. */
    public boolean isActiveProjectOf(final int projectId, final int pillarId) {
        return projectRepository.findById(projectId).filter(Project::isActive).filter(project -> project.getPillarId() == pillarId).isPresent();
    }

    /** Projects by id, retired and deleted ones included, so old records still show them. */
    public Map<Integer, ProjectSnapshotDto> findSnapshots(final Collection<Integer> projectIds) {
        return projectRepository.findAllById(projectIds).stream().map(projectMapper::toDto)
                .collect(Collectors.toMap(ProjectSnapshotDto::getId, project -> project));
    }

    /** Names by project id, retired and deleted ones included, so old records still show them. */
    public Map<Integer, String> findNames(final Collection<Integer> projectIds) {
        return projectRepository.findAllById(projectIds).stream().collect(Collectors.toMap(Project::getId, Project::getName));
    }
}
