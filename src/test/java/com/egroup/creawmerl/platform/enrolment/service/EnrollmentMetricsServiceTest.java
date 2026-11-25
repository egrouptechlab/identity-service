package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentMetricsDto;
import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.enrolment.repository.LiveEnrollmentRow;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EnrollmentMetricsService: a pillar's live enrolments for the summaries")
class EnrollmentMetricsServiceTest {

    @Mock private EnrollmentRepository enrollmentRepository;
    @InjectMocks private EnrollmentMetricsService service;

    @Test
    @DisplayName("counts totals, open and active enrolments, enrolled people and enrolments at each stage")
    void countsLiveEnrollments() {
        when(enrollmentRepository.findLiveRowsIn(1)).thenReturn(List.of(
                new LiveEnrollmentRow(10, 100, null, EnrollmentStatus.OPEN, 5),
                new LiveEnrollmentRow(11, 100, null, EnrollmentStatus.CLOSED, 6),
                new LiveEnrollmentRow(12, null, 200, null, 5),
                new LiveEnrollmentRow(13, 101, null, EnrollmentStatus.OPEN, null)));

        PillarEnrollmentMetricsDto metrics = service.countLiveEnrollments(1);

        assertThat(metrics.getTotal()).isEqualTo(4);
        assertThat(metrics.getEnrollmentIds()).containsExactly(10, 11, 12, 13);
        assertThat(metrics.getOpenEnrollmentIds()).containsExactly(10, 13);
        assertThat(metrics.getActive()).isEqualTo(3);
        assertThat(metrics.getParticipantIds()).containsExactlyInAnyOrder(100, 101);
        assertThat(metrics.getOrganisationIds()).containsExactly(200);
        assertThat(metrics.getCountsByStage()).isEqualTo(Map.of(5, 2L, 6, 1L));
    }
}
