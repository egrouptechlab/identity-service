package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.TraineeMetricsDto;
import com.egroup.creawmerl.pillars.wee.repository.WeeMetricsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;

/**
 * WEE counts for the pillar summaries, over the live enrolments the caller passes. No permission is checked
 * here: callers check the route's pillar.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WeeMetricsService {

    private final WeeMetricsRepository metricsRepository;

    public TraineeMetricsDto countTrainees(final Collection<Integer> enrollmentIds) {
        return enrollmentIds.isEmpty() ? TraineeMetricsDto.builder().build() : metricsRepository.countTrainees(enrollmentIds);
    }

    /** Enrolments without a {@code GRADUATED} graduation. */
    public long countInPipeline(final Collection<Integer> enrollmentIds) {
        return enrollmentIds.isEmpty() ? 0 : enrollmentIds.size() - metricsRepository.countGraduated(enrollmentIds);
    }

    /** Applications not yet decided; one tied to an enrolment counts only under these enrolments. */
    public long countGrantsPending(final Collection<Integer> enrollmentIds) {
        return metricsRepository.countGrantsPending(enrollmentIds);
    }
}
