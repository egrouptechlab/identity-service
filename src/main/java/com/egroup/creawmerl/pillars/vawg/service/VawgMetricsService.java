package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.pillars.vawg.dto.VawgCaseMetricsDto;
import com.egroup.creawmerl.pillars.vawg.repository.VawgMetricsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;

/**
 * VAWG counts for the pillar summaries, over the live enrolments the caller passes. No permission is checked
 * here: callers check the route's pillar. No enrolments means zero everywhere.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VawgMetricsService {

    private final VawgMetricsRepository metricsRepository;

    public VawgCaseMetricsDto countCases(final Collection<Integer> enrollmentIds, final LocalDate quarterStart, final LocalDate quarterEnd) {
        return enrollmentIds.isEmpty() ? VawgCaseMetricsDto.builder().build()
                : metricsRepository.countCases(enrollmentIds, quarterStart, quarterEnd);
    }

    /** Of these enrolments, those whose latest risk assessment is high or severe. */
    public long countHighRisk(final Collection<Integer> enrollmentIds) {
        return enrollmentIds.isEmpty() ? 0 : metricsRepository.countHighRisk(enrollmentIds);
    }
}
