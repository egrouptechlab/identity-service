package com.egroup.creawmerl.reporting;

import com.egroup.creawmerl.platform.projects.mapper.ProjectMapper;
import com.egroup.creawmerl.platform.projects.model.Project;
import com.egroup.creawmerl.platform.projects.repository.ProjectRepository;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProjectQueryServiceTest {
    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final ProjectService queries = new ProjectService(projects, new ProjectMapper());

    @Test
    void returnsActiveProject() {
        Project project = project();
        when(projects.findByIdAndDeletedFalse(7)).thenReturn(Optional.of(project));
        assertThat(queries.getActiveProject(7)).satisfies(reference -> {
            assertThat(reference.getId()).isEqualTo(7);
            assertThat(reference.getPillarId()).isEqualTo(3);
            assertThat(reference.getName()).isEqualTo("SRHR Youth");
        });
    }

    @Test
    void hidesInactiveProjects() {
        Project project = project();
        project.setStatus("INACTIVE");
        when(projects.findByIdAndDeletedFalse(7)).thenReturn(Optional.of(project));
        assertThatThrownBy(() -> queries.getActiveProject(7)).isInstanceOf(NotFoundException.class);
        project.setDeleted(true);
        assertThatThrownBy(() -> queries.getActiveProject(7)).isInstanceOf(NotFoundException.class);
        when(projects.findByIdAndDeletedFalse(7)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> queries.getProject(7)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void preservesDefaultProjectAndHistoricalNamesForReferrals() {
        when(projects.findFirstByPillarIdAndStatusAndDeletedFalseOrderByIdAsc(3, "ACTIVE"))
                .thenReturn(Optional.of(project()));
        assertThat(queries.findDefaultProjectId(3)).contains(7);
        when(projects.findById(7)).thenReturn(Optional.of(project()));
        assertThat(queries.isActiveProjectOf(7, 3)).isTrue();
        assertThat(queries.isActiveProjectOf(7, 4)).isFalse();
    }

    private Project project() {
        Project project = new Project();
        project.setId(7);
        project.setPillarId(3);
        project.setName("SRHR Youth");
        return project;
    }
}
