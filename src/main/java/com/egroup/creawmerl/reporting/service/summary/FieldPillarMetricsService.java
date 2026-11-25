package com.egroup.creawmerl.reporting.service.summary;

import com.egroup.creawmerl.pillars.vawg.service.VawgMetricsService;
import com.egroup.creawmerl.pillars.wee.service.WeeMetricsService;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentMetricsDto;
import com.egroup.creawmerl.platform.enrolment.service.EnrollmentMetricsService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.service.ProgrammeMetricsService;
import com.egroup.creawmerl.reporting.dto.FieldPillarSummaryDto;
import com.egroup.creawmerl.reporting.dto.PillarMetricDto;
import com.egroup.creawmerl.reporting.mapper.PillarSummaryMapper;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * The field app's pillar Home numbers (mobile contract, Pillar home summary), in {@code DASHBOARD_METRIC} order.
 * The route needs {@code PARTICIPANT_READ} for the pillar. Leadership and WROs have none.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FieldPillarMetricsService {

    private final PillarService pillarService;
    private final EnrollmentMetricsService enrollmentMetricsService;
    private final VawgMetricsService vawgMetricsService;
    private final WeeMetricsService weeMetricsService;
    private final ProgrammeMetricsService programmeMetricsService;
    private final PillarSummaryMapper summaryMapper;
    private final Clock clock;

    public FieldPillarSummaryDto summarisePillar(final String pillar) {
        int pillarId = pillarService.findActivePillarId(pillar).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        String pillarCode = pillarService.findCodesById().get(pillarId);
        if (pillarCode == null) {
            log.error("[SUMMARY][Field] active pillar has no code in the pillar lookup, serving no metrics: pillarId={}", pillarId);
        }
        List<PillarMetricDto> metrics = switch (pillarCode) {
            case "VAWG" -> listVawgMetrics(pillarId);
            case "WEE" -> listWeeMetrics(pillarId);
            case "SRHR" -> listSrhrMetrics(pillarId);
            case null, default -> List.of();
        };
        return summaryMapper.toFieldSummary(pillarId, metrics);
    }

    private List<PillarMetricDto> listVawgMetrics(final int pillarId) {
        List<Integer> open = enrollmentMetricsService.countLiveEnrollments(pillarId).getOpenEnrollmentIds();
        return List.of(summaryMapper.toMetric("OPEN_CASES", open.size()),
                summaryMapper.toMetric("HIGH_RISK_CASES", vawgMetricsService.countHighRisk(open)));
    }

    private List<PillarMetricDto> listWeeMetrics(final int pillarId) {
        PillarEnrollmentMetricsDto enrollments = enrollmentMetricsService.countLiveEnrollments(pillarId);
        return List.of(summaryMapper.toMetric("IN_PIPELINE", weeMetricsService.countInPipeline(enrollments.getEnrollmentIds())),
                summaryMapper.toMetric("GRANTS_PENDING", weeMetricsService.countGrantsPending(enrollments.getEnrollmentIds())),
                summaryMapper.toMetric("IN_TRAINING", weeMetricsService.countTrainees(enrollments.getEnrollmentIds()).getInTraining()));
    }

    private List<PillarMetricDto> listSrhrMetrics(final int pillarId) {
        List<Integer> enrollmentIds = enrollmentMetricsService.countLiveEnrollments(pillarId).getEnrollmentIds();
        LocalDate today = SummaryPeriod.today(clock);
        return List.of(summaryMapper.toMetric("REACHED_THIS_QUARTER", programmeMetricsService.countPeopleReached(pillarId, enrollmentIds,
                        SummaryPeriod.QUARTER.startOn(today), SummaryPeriod.QUARTER.endOn(today))),
                summaryMapper.toMetric("SESSIONS_TODAY", programmeMetricsService.countSessions(pillarId, enrollmentIds, today, today)));
    }
}
