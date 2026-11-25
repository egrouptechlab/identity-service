package com.egroup.creawmerl.reporting.service.summary;

import com.egroup.creawmerl.pillars.vawg.service.VawgMetricsService;
import com.egroup.creawmerl.pillars.wee.dto.TraineeMetricsDto;
import com.egroup.creawmerl.pillars.wee.service.WeeMetricsService;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentMetricsDto;
import com.egroup.creawmerl.platform.enrolment.service.EnrollmentMetricsService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.service.ProgrammeMetricsService;
import com.egroup.creawmerl.reporting.dto.FieldPillarSummaryDto;
import com.egroup.creawmerl.reporting.dto.PillarMetricDto;
import com.egroup.creawmerl.reporting.mapper.PillarSummaryMapper;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FieldPillarMetricsService: the field app's pillar Home numbers")
class FieldPillarMetricsServiceTest {

    /** 22:30 UTC on 31 December is 1 January 2027 in Nairobi. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-31T22:30:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 1);

    @Mock private PillarService pillarService;
    @Mock private EnrollmentMetricsService enrollmentMetricsService;
    @Mock private VawgMetricsService vawgMetricsService;
    @Mock private WeeMetricsService weeMetricsService;
    @Mock private ProgrammeMetricsService programmeMetricsService;

    private FieldPillarMetricsService service;

    @BeforeEach
    void setUp() {
        service = new FieldPillarMetricsService(pillarService, enrollmentMetricsService, vawgMetricsService, weeMetricsService,
                programmeMetricsService, new PillarSummaryMapper(), CLOCK);
    }

    @Test
    @DisplayName("VAWG: open cases, then those whose latest assessment is high risk")
    void vawgMetrics() {
        stubPillar("vawg", 1, "VAWG");
        when(enrollmentMetricsService.countLiveEnrollments(1)).thenReturn(enrollments(List.of(10, 11, 12), List.of(10, 12)));
        when(vawgMetricsService.countHighRisk(List.of(10, 12))).thenReturn(1L);

        FieldPillarSummaryDto summary = service.summarisePillar("vawg");

        assertThat(summary.getPillarId()).isEqualTo(1);
        assertThat(summary.getMetrics()).extracting(PillarMetricDto::getCode, PillarMetricDto::getValue)
                .containsExactly(tuple("OPEN_CASES", 2L), tuple("HIGH_RISK_CASES", 1L));
    }

    @Test
    @DisplayName("WEE: in the pipeline, grants pending, in training")
    void weeMetrics() {
        stubPillar("wee", 2, "WEE");
        PillarEnrollmentMetricsDto enrollments = enrollments(List.of(20, 21), List.of());
        when(enrollmentMetricsService.countLiveEnrollments(2)).thenReturn(enrollments);
        when(weeMetricsService.countInPipeline(enrollments.getEnrollmentIds())).thenReturn(2L);
        when(weeMetricsService.countGrantsPending(enrollments.getEnrollmentIds())).thenReturn(5L);
        when(weeMetricsService.countTrainees(enrollments.getEnrollmentIds())).thenReturn(TraineeMetricsDto.builder().inTraining(1).build());

        assertThat(service.summarisePillar("wee").getMetrics()).extracting(PillarMetricDto::getCode, PillarMetricDto::getValue)
                .containsExactly(tuple("IN_PIPELINE", 2L), tuple("GRANTS_PENDING", 5L), tuple("IN_TRAINING", 1L));
    }

    @Test
    @DisplayName("SRHR: people reached this Nairobi quarter, then sessions today")
    void srhrMetrics() {
        stubPillar("srhr", 3, "SRHR");
        List<Integer> live = List.of(30);
        when(enrollmentMetricsService.countLiveEnrollments(3)).thenReturn(enrollments(live, List.of()));
        when(programmeMetricsService.countPeopleReached(3, live, TODAY, LocalDate.of(2027, 3, 31))).thenReturn(40L);
        when(programmeMetricsService.countSessions(3, live, TODAY, TODAY)).thenReturn(2L);

        assertThat(service.summarisePillar("srhr").getMetrics()).extracting(PillarMetricDto::getCode, PillarMetricDto::getValue)
                .containsExactly(tuple("REACHED_THIS_QUARTER", 40L), tuple("SESSIONS_TODAY", 2L));
    }

    @Test
    @DisplayName("Leadership has no metrics")
    void leadershipHasNone() {
        stubPillar("4", 4, "LEADERSHIP");

        assertThat(service.summarisePillar("4").getMetrics()).isEmpty();
        verifyNoInteractions(enrollmentMetricsService, vawgMetricsService, weeMetricsService, programmeMetricsService);
    }

    @Test
    @DisplayName("an unknown pillar is not found")
    void unknownPillarIsNotFound() {
        when(pillarService.findActivePillarId("skilling")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.summarisePillar("skilling")).isInstanceOf(NotFoundException.class);
    }

    private void stubPillar(final String route, final int id, final String code) {
        when(pillarService.findActivePillarId(route)).thenReturn(Optional.of(id));
        when(pillarService.findCodesById()).thenReturn(Map.of(id, code));
    }

    private static PillarEnrollmentMetricsDto enrollments(final List<Integer> ids, final List<Integer> openIds) {
        return PillarEnrollmentMetricsDto.builder().enrollmentIds(ids).openEnrollmentIds(openIds)
                .participantIds(Set.of()).organisationIds(Set.of()).countsByStage(Map.of()).build();
    }
}
