package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.pillars.vawg.dto.VawgCaseMetricsDto;
import com.egroup.creawmerl.pillars.vawg.repository.VawgMetricsRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("VawgMetricsService: case counts for the pillar summaries")
class VawgMetricsServiceTest {

    private static final LocalDate START = LocalDate.of(2026, 10, 1);
    private static final LocalDate END = LocalDate.of(2026, 12, 31);

    @Mock private VawgMetricsRepository metricsRepository;
    @InjectMocks private VawgMetricsService service;

    @Test
    @DisplayName("no enrolments means zero everywhere, without a query")
    void noEnrollmentsMeansZero() {
        assertThat(service.countCases(List.of(), START, END)).usingRecursiveComparison().isEqualTo(VawgCaseMetricsDto.builder().build());
        assertThat(service.countHighRisk(List.of())).isZero();
        verifyNoInteractions(metricsRepository);
    }

    @Test
    @DisplayName("counts the enrolments' cases and high-risk enrolments")
    void countsCases() {
        VawgCaseMetricsDto cases = VawgCaseMetricsDto.builder().openCases(2).concluded(1).build();
        when(metricsRepository.countCases(List.of(1, 2), START, END)).thenReturn(cases);
        when(metricsRepository.countHighRisk(List.of(1, 2))).thenReturn(1L);

        assertThat(service.countCases(List.of(1, 2), START, END)).isSameAs(cases);
        assertThat(service.countHighRisk(List.of(1, 2))).isEqualTo(1);
    }
}
