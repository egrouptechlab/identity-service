package com.egroup.creawmerl.reporting;

import com.egroup.creawmerl.platform.pillar.dto.PillarSummaryDto;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.reporting.service.report.ReportCatalogQueryService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.wee.dto.GrantAwardCatalogSnapshotDto;
import com.egroup.creawmerl.pillars.wee.service.GrantAwardCatalogQueryService;
import com.egroup.creawmerl.reporting.service.access.ReportAccess;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.security.PermissionCode;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReportCatalogServiceTest {
    @Test
    void includesOnlyActiveVisibleProjectsAndTheirOwnersAndReportableAwards() {
        ProjectService projects = mock(ProjectService.class);
        PillarService pillars = mock(PillarService.class);
        UserDirectoryService users = mock(UserDirectoryService.class);
        GrantAwardCatalogQueryService awards = mock(GrantAwardCatalogQueryService.class);
        PermissionEvaluator permissions = mock(PermissionEvaluator.class);
        when(permissions.findPillarsWith(PermissionCode.REPORT_READ)).thenReturn(PillarScope.ALL);
        var service = new ReportCatalogQueryService(projects, pillars, users, awards, new ReportAccess(permissions));
        when(pillars.findActivePillarIds()).thenReturn(Set.of(3, 4));
        when(projects.findByDeletedFalse()).thenReturn(List.of(
                project(1, 3, "ACTIVE"), project(2, 4, "ACTIVE"), project(3, 3, "INACTIVE")));
        when(pillars.findLeadUserIdsById()).thenReturn(Map.of(3, 7));
        when(pillars.listActivePillarSummaries()).thenReturn(List.of(
                PillarSummaryDto.builder()
                        .id(3)
                        .code("WEE")
                        .name("WEE")
                        .active(true)
                        .build(),
                PillarSummaryDto.builder()
                        .id(4)
                        .code("SRHR")
                        .name("SRHR")
                        .active(true)
                        .build()));
        when(users.findFullNames(any())).thenReturn(Map.of(7, "WEE lead"));
        when(awards.listReportableAwards(List.of(1, 2))).thenReturn(List.of(
                new GrantAwardCatalogSnapshotDto(8, 9, 1), new GrantAwardCatalogSnapshotDto(9, 10, 2)));
        var result = service.getCatalog();
        assertThat(result.getProjects()).extracting(row -> row.getId()).containsExactly(1, 2);
        assertThat(result.getPillars()).extracting(row -> row.getLeadUserId()).containsExactly(7, null);
        assertThat(result.getOwners()).extracting(row -> row.getName()).containsExactly("WEE lead");
        assertThat(result.getAwards()).extracting(award -> award.getId()).containsExactly(8, 9);
    }

    private ProjectSnapshotDto project(int id, int pillar, String status) {
        return ProjectSnapshotDto.builder().id(id).pillarId(pillar).status(status).name("Project " + id).build();
    }
}
