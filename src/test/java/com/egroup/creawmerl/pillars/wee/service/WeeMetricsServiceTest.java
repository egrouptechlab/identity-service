package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.TraineeMetricsDto;
import com.egroup.creawmerl.pillars.wee.repository.WeeMetricsRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WeeMetricsService: trainee and grant counts for the pillar summaries")
class WeeMetricsServiceTest {

    @Mock private WeeMetricsRepository metricsRepository;
    @InjectMocks private WeeMetricsService service;

    @Test
    @DisplayName("no enrolments means zero trainees and none in the pipeline, without a query")
    void noEnrollmentsMeansZero() {
        assertThat(service.countTrainees(List.of())).usingRecursiveComparison().isEqualTo(TraineeMetricsDto.builder().build());
        assertThat(service.countInPipeline(List.of())).isZero();
        verifyNoInteractions(metricsRepository);
    }

    @Test
    @DisplayName("in the pipeline = live enrolments without a graduation")
    void inPipelineExcludesGraduates() {
        when(metricsRepository.countGraduated(List.of(1, 2, 3))).thenReturn(1L);

        assertThat(service.countInPipeline(List.of(1, 2, 3))).isEqualTo(2);
    }

    @Test
    @DisplayName("grants pending and trainees come from the repository")
    void countsGrantsAndTrainees() {
        TraineeMetricsDto trainees = TraineeMetricsDto.builder().enrolled(3).inTraining(2).build();
        when(metricsRepository.countGrantsPending(List.of(1))).thenReturn(4L);
        when(metricsRepository.countTrainees(List.of(1))).thenReturn(trainees);

        assertThat(service.countGrantsPending(List.of(1))).isEqualTo(4);
        assertThat(service.countTrainees(List.of(1))).isSameAs(trainees);
    }
}
