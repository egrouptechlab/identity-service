package com.egroup.creawmerl.platform.projects.service;

import com.egroup.creawmerl.platform.projects.mapper.ProjectMapper;
import com.egroup.creawmerl.platform.projects.model.Project;
import com.egroup.creawmerl.platform.projects.repository.ProjectRepository;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProjectService: the PROJECT list in /references")
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;
    @Spy
    private ProjectMapper projectMapper;
    @InjectMocks
    private ProjectService service;

    @Test
    @DisplayName("lists every project that isn't deleted, numbered by name, pointing to its pillar and flagging retired ones")
    void listOptions() {
        when(projectRepository.findByDeletedFalseOrderByNameAscIdAsc())
                .thenReturn(List.of(project(4, 2, "WEE Grants 2026", RecordStatus.ACTIVE), project(9, 2, "WEE Pilot", RecordStatus.INACTIVE)));

        assertThat(service.listOptions()).containsExactly(
                ReferenceListItemResponseDto.builder().id(4).label("WEE Grants 2026").order(1).active(true).parentId(2).build(),
                ReferenceListItemResponseDto.builder().id(9).label("WEE Pilot").order(2).active(false).parentId(2).build());
    }

    private static Project project(final int id, final int pillarId, final String name, final RecordStatus status) {
        Project project = new Project();
        project.setId(id);
        project.setPillarId(pillarId);
        project.setName(name);
        project.setStatus(status.name());
        return project;
    }
}
