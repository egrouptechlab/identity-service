package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentMetricsDto;
import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.enrolment.repository.LiveEnrollmentRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Counts a pillar's live enrolments for the pillar summaries. No permission is checked here: callers check the route's pillar. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EnrollmentMetricsService {

    private final EnrollmentRepository enrollmentRepository;

    public PillarEnrollmentMetricsDto countLiveEnrollments(final int pillarId) {
        List<LiveEnrollmentRow> rows = enrollmentRepository.findLiveRowsIn(pillarId);
        return PillarEnrollmentMetricsDto.builder()
                .enrollmentIds(rows.stream().map(LiveEnrollmentRow::id).toList())
                .openEnrollmentIds(rows.stream().filter(row -> row.enrollmentStatus() == EnrollmentStatus.OPEN).map(LiveEnrollmentRow::id).toList())
                .active(rows.stream().filter(row -> row.enrollmentStatus() != EnrollmentStatus.CLOSED).count())
                .participantIds(rows.stream().map(LiveEnrollmentRow::participantId).filter(Objects::nonNull).collect(Collectors.toSet()))
                .organisationIds(rows.stream().map(LiveEnrollmentRow::organisationId).filter(Objects::nonNull).collect(Collectors.toSet()))
                .countsByStage(rows.stream().filter(row -> row.currentStageId() != null)
                        .collect(Collectors.groupingBy(LiveEnrollmentRow::currentStageId, Collectors.counting())))
                .build();
    }
}
