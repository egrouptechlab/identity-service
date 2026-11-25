package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.ProjectGrantMetricsDto;
import com.egroup.creawmerl.pillars.wee.repository.ProjectGrantMetricsRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectGrantMetricsService {

    private final ProjectGrantMetricsRepository metricsRepository;
    private final WeeGrantApplicationRepository applicationRepository;

    public Map<Integer, ProjectGrantMetricsDto> findForProjects(final List<Integer> projectIds, final LocalDate asOf) {
        if (projectIds.isEmpty()) return Map.of();
        Map<Integer, ProjectGrantMetricsDto> metrics = new HashMap<>();
        projectIds.forEach(id -> metrics.put(id, emptyMetrics(id)));
        metricsRepository.findForProjects(List.copyOf(projectIds), asOf)
                .forEach(value -> metrics.put(value.getProjectId(), value));
        return Map.copyOf(metrics);
    }

    public boolean hasGrantApplications(final Integer projectId) {
        return applicationRepository.existsByProjectIdAndDeletedFalse(projectId);
    }

    private static ProjectGrantMetricsDto emptyMetrics(final Integer projectId) {
        return ProjectGrantMetricsDto.builder()
                .projectId(projectId)
                .applicationsCount(0)
                .awardsCount(0)
                .awardedTotal(BigDecimal.ZERO)
                .disbursedTotal(BigDecimal.ZERO)
                .overdueReportsCount(0)
                .build();
    }
}
