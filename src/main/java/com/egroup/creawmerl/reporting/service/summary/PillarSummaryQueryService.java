package com.egroup.creawmerl.reporting.service.summary;

import com.egroup.creawmerl.pillars.vawg.service.VawgMetricsService;
import com.egroup.creawmerl.pillars.wee.service.WeeMetricsService;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentMetricsDto;
import com.egroup.creawmerl.platform.enrolment.service.EnrollmentMetricsService;
import com.egroup.creawmerl.platform.location.dto.WardPlaceDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.pillar.dto.PillarSummaryDto;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.platform.programmes.service.ProgrammeMetricsService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.reporting.dto.CurriculumCardDto;
import com.egroup.creawmerl.reporting.dto.PillarSummaryResponseDto;
import com.egroup.creawmerl.reporting.dto.SessionsCardDto;
import com.egroup.creawmerl.reporting.dto.SummaryCardsDto;
import com.egroup.creawmerl.reporting.dto.SummaryPillarDto;
import com.egroup.creawmerl.reporting.dto.TraineesCardDto;
import com.egroup.creawmerl.reporting.dto.VawgCardDto;
import com.egroup.creawmerl.reporting.mapper.PillarSummaryMapper;
import com.egroup.creawmerl.reporting.service.project.ProjectReadService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The portal's pillar page (portal contract, GET /pillars/:pillar/summary). The route needs {@code REPORT_READ}
 * for the pillar, which covers every block: the cards are counts, not records.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PillarSummaryQueryService {

    static final int PROJECT_CARDS = 8;
    private static final String VAWG = "VAWG";
    private static final String WEE = "WEE";
    private static final String SRHR = "SRHR";

    private final PillarService pillarService;
    private final UserDirectoryService userDirectoryService;
    private final PipelineService pipelineService;
    private final EnrollmentMetricsService enrollmentMetricsService;
    private final ParticipantDirectoryService participantDirectoryService;
    private final LocationService locationService;
    private final ProjectReadService projectReadService;
    private final VawgMetricsService vawgMetricsService;
    private final WeeMetricsService weeMetricsService;
    private final ProgrammeMetricsService programmeMetricsService;
    private final PillarSummaryMapper summaryMapper;
    private final Clock clock;

    /** {@code pillar} is an active pillar's code or id; {@code period} is {@code quarter}, {@code year} or {@code all}. */
    public PillarSummaryResponseDto summarisePillar(final String pillar, final String period) {
        int pillarId = pillarService.findActivePillarId(pillar).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        PillarSummaryDto summary = pillarService.listPillars().stream().filter(found -> found.getId() == pillarId).findFirst()
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        PillarEnrollmentMetricsDto enrollments = enrollmentMetricsService.countLiveEnrollments(pillarId);
        return summaryMapper.toSummary(toPillar(summary),
                pipelineService.findActivePipeline(pillarId)
                        .map(pipeline -> summaryMapper.toPipeline(pipeline, enrollments.getCountsByStage())).orElse(null),
                summaryMapper.toEnrollments(enrollments, listCounties(enrollments)),
                projectReadService.listEndingSoonest(pillarId, PROJECT_CARDS).stream().map(summaryMapper::toProjectCard).toList(),
                toCards(summary.getCode(), pillarId, enrollments, SummaryPeriod.parse(period), SummaryPeriod.today(clock)));
    }

    private SummaryPillarDto toPillar(final PillarSummaryDto pillar) {
        Integer leadUserId = pillarService.findLeadUserIdsById().get(pillar.getId());
        String leadName = leadUserId == null ? null : userDirectoryService.findFullNames(List.of(leadUserId)).get(leadUserId);
        return summaryMapper.toPillar(pillar, leadUserId, leadName);
    }

    /** Distinct county names, alphabetical, of the wards of the enrolled participants and organisations. */
    private List<String> listCounties(final PillarEnrollmentMetricsDto enrollments) {
        Set<Integer> wardIds = participantDirectoryService.findWardIds(enrollments.getParticipantIds(), enrollments.getOrganisationIds());
        if (wardIds.isEmpty()) return List.of();
        return locationService.findWardPlaces(wardIds).values().stream()
                .map(WardPlaceDto::countyName).filter(Objects::nonNull).distinct().sorted().toList();
    }

    private SummaryCardsDto toCards(final String code, final int pillarId, final PillarEnrollmentMetricsDto enrollments,
                                    final SummaryPeriod period, final LocalDate today) {
        return summaryMapper.toCards(
                VAWG.equals(code) ? toVawgCard(enrollments, today) : null,
                SRHR.equals(code) || WEE.equals(code) ? toSessionsCard(pillarId, enrollments, WEE.equals(code), period, today) : null,
                SRHR.equals(code) ? toCurriculumCard(pillarId, enrollments, today) : null,
                WEE.equals(code) ? toTraineesCard(enrollments) : null);
    }

    private VawgCardDto toVawgCard(final PillarEnrollmentMetricsDto enrollments, final LocalDate today) {
        return summaryMapper.toVawgCard(enrollments.getTotal(), vawgMetricsService.countCases(enrollments.getEnrollmentIds(),
                SummaryPeriod.QUARTER.startOn(today), SummaryPeriod.QUARTER.endOn(today)));
    }

    private SessionsCardDto toSessionsCard(final int pillarId, final PillarEnrollmentMetricsDto enrollments, final boolean withTrainingModules,
                                           final SummaryPeriod period, final LocalDate today) {
        return summaryMapper.toSessionsCard(period.code(),
                programmeMetricsService.summariseSessions(pillarId, enrollments.getEnrollmentIds(), withTrainingModules, period.startOn(today), period.endOn(today)));
    }

    private CurriculumCardDto toCurriculumCard(final int pillarId, final PillarEnrollmentMetricsDto enrollments, final LocalDate today) {
        return summaryMapper.toCurriculumCard(programmeMetricsService.countCurriculum(pillarId,
                enrollments.getEnrollmentIds(), enrollments.getParticipantIds(), today));
    }

    private TraineesCardDto toTraineesCard(final PillarEnrollmentMetricsDto enrollments) {
        return summaryMapper.toTraineesCard(weeMetricsService.countTrainees(enrollments.getEnrollmentIds()));
    }
}
