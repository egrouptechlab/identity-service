package com.egroup.creawmerl.reporting.service.summary;

import com.egroup.creawmerl.pillars.vawg.dto.VawgCaseMetricsDto;
import com.egroup.creawmerl.pillars.vawg.service.VawgMetricsService;
import com.egroup.creawmerl.pillars.wee.dto.TraineeMetricsDto;
import com.egroup.creawmerl.pillars.wee.service.WeeMetricsService;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentMetricsDto;
import com.egroup.creawmerl.platform.enrolment.service.EnrollmentMetricsService;
import com.egroup.creawmerl.platform.location.dto.WardPlaceDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.pillar.dto.PillarSummaryDto;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.PipelineStagesResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.platform.programmes.dto.CoverageTopicDto;
import com.egroup.creawmerl.platform.programmes.dto.CurriculumMetricsDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionCoverageDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionMetricsDto;
import com.egroup.creawmerl.platform.programmes.service.ProgrammeMetricsService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.reporting.dto.CurriculumBucketDto;
import com.egroup.creawmerl.reporting.dto.PillarSummaryResponseDto;
import com.egroup.creawmerl.reporting.dto.ProjectResponseDto;
import com.egroup.creawmerl.reporting.dto.SummaryStageDto;
import com.egroup.creawmerl.reporting.dto.TraineesCardDto;
import com.egroup.creawmerl.reporting.mapper.PillarSummaryMapper;
import com.egroup.creawmerl.reporting.service.project.ProjectReadService;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PillarSummaryQueryService: the portal's pillar page")
class PillarSummaryQueryServiceTest {

    /** 22:30 UTC on 31 December is already 1 January 2027, the first quarter, in Nairobi. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-31T22:30:00Z"), ZoneOffset.UTC);
    private static final LocalDate Q1_START = LocalDate.of(2027, 1, 1);
    private static final LocalDate Q1_END = LocalDate.of(2027, 3, 31);

    @Mock private PillarService pillarService;
    @Mock private UserDirectoryService userDirectoryService;
    @Mock private PipelineService pipelineService;
    @Mock private EnrollmentMetricsService enrollmentMetricsService;
    @Mock private ParticipantDirectoryService participantDirectoryService;
    @Mock private LocationService locationService;
    @Mock private ProjectReadService projectReadService;
    @Mock private VawgMetricsService vawgMetricsService;
    @Mock private WeeMetricsService weeMetricsService;
    @Mock private ProgrammeMetricsService programmeMetricsService;

    private PillarSummaryQueryService service;

    @BeforeEach
    void setUp() {
        service = new PillarSummaryQueryService(pillarService, userDirectoryService, pipelineService, enrollmentMetricsService,
                participantDirectoryService, locationService, projectReadService, vawgMetricsService, weeMetricsService,
                programmeMetricsService, new PillarSummaryMapper(), CLOCK);
    }

    @Test
    @DisplayName("VAWG: header with lead, stage counts, enrolments with counties, project cards and only the VAWG card")
    void summarisesVawg() {
        PillarEnrollmentMetricsDto enrollments = stubPillar("vawg", 1, "VAWG", enrollments(List.of(10, 11, 12), Map.of(5, 2L)));
        when(pillarService.findLeadUserIdsById()).thenReturn(Map.of(1, 7));
        when(userDirectoryService.findFullNames(List.of(7))).thenReturn(Map.of(7, "Jane Lead"));
        when(pipelineService.findActivePipeline(1)).thenReturn(Optional.of(new PipelineStagesResponseDto(4, "Survivor pathway", 1, 2, List.of(
                new StageResponseDto(5, "INTAKE", "Intake", 1, false), new StageResponseDto(6, "SAFETY", "Safety plan", 2, false)))));
        when(participantDirectoryService.findWardIds(enrollments.getParticipantIds(), enrollments.getOrganisationIds())).thenReturn(Set.of(30, 31, 32));
        Map<Integer, WardPlaceDto> wards = new HashMap<>();
        wards.put(30, new WardPlaceDto(30, "Kibra", 1, "Nairobi"));
        wards.put(31, new WardPlaceDto(31, "Kondele", 2, "Kisumu"));
        wards.put(32, new WardPlaceDto(32, "Langata", 1, "Nairobi"));
        when(locationService.findWardPlaces(Set.of(30, 31, 32))).thenReturn(wards);
        when(projectReadService.listEndingSoonest(1, PillarSummaryQueryService.PROJECT_CARDS)).thenReturn(List.of(ProjectResponseDto.builder()
                .id(9).name("Safe homes").pillarId(1).donorName("Donor").endDate(LocalDate.of(2027, 2, 1)).applicationsCount(3).reportsOverdue(1).build()));
        when(vawgMetricsService.countCases(enrollments.getEnrollmentIds(), Q1_START, Q1_END))
                .thenReturn(VawgCaseMetricsDto.builder().openCases(2).concluded(1).counsellingThisQuarter(4).build());

        PillarSummaryResponseDto summary = service.summarisePillar("vawg", null);

        assertThat(summary.getPillar().getLeadName()).isEqualTo("Jane Lead");
        assertThat(summary.getPillar().getLeadUserId()).isEqualTo(7);
        assertThat(summary.getPillar().getStatus()).isEqualTo("ACTIVE");
        assertThat(summary.getPipeline().getName()).isEqualTo("Survivor pathway");
        assertThat(summary.getPipeline().getStages()).extracting(SummaryStageDto::getName, SummaryStageDto::getCount)
                .containsExactly(tuple("Intake", 2L), tuple("Safety plan", 0L));
        assertThat(summary.getEnrollments().getTotal()).isEqualTo(3);
        assertThat(summary.getEnrollments().getCounties()).containsExactly("Kisumu", "Nairobi");
        assertThat(summary.getProjects()).singleElement().satisfies(project -> {
            assertThat(project.getName()).isEqualTo("Safe homes");
            assertThat(project.getReportsOverdue()).isEqualTo(1);
        });
        assertThat(summary.getCards().getVawg().getSurvivors()).isEqualTo(3);
        assertThat(summary.getCards().getVawg().getOpenCases()).isEqualTo(2);
        assertThat(summary.getCards().getSessions()).isNull();
        assertThat(summary.getCards().getCurriculum()).isNull();
        assertThat(summary.getCards().getTrainees()).isNull();
    }

    @Test
    @DisplayName("SRHR: sessions over the requested period and the curriculum card")
    void summarisesSrhr() {
        PillarEnrollmentMetricsDto enrollments = stubPillar("3", 3, "SRHR", enrollments(List.of(20), Map.of()));
        stubNoHeaderExtras(3);
        SessionCoverageDto talks = SessionCoverageDto.builder().activityTypeId(10).name("Talks").otherTopics(List.of()).topics(List.of(
                CoverageTopicDto.builder().topicId(1).name("Consent").sequenceNo(1).sessions(2).build(),
                CoverageTopicDto.builder().topicId(2).name("Contraception").sequenceNo(2).sessions(0).build())).build();
        when(programmeMetricsService.summariseSessions(3, List.of(20), false, Q1_START, LocalDate.of(2027, 12, 31)))
                .thenReturn(SessionMetricsDto.builder().sessionsHeld(2).peopleReached(15).coverage(List.of(talks)).build());
        when(programmeMetricsService.countCurriculum(3, enrollments.getEnrollmentIds(), enrollments.getParticipantIds(), Q1_START))
                .thenReturn(CurriculumMetricsDto.builder().participants(5).notStarted(2).inProgress(2).completed(1).behind(1).build());

        PillarSummaryResponseDto summary = service.summarisePillar("3", "YEAR");

        assertThat(summary.getCards().getSessions().getPeriod()).isEqualTo("year");
        assertThat(summary.getCards().getSessions().getSummary().getTopicsCovered()).isEqualTo(1);
        assertThat(summary.getCards().getSessions().getSummary().getTopicsPlanned()).isEqualTo(2);
        assertThat(summary.getCards().getSessions().getSummary().getActiveTypes()).isEqualTo(1);
        assertThat(summary.getCards().getCurriculum().getBuckets()).extracting(CurriculumBucketDto::getLabel, CurriculumBucketDto::getCount)
                .containsExactly(tuple("Not started", 2L), tuple("In progress", 2L), tuple("Completed", 1L));
        assertThat(summary.getCards().getCurriculum().getBehind()).isEqualTo(1);
        assertThat(summary.getCards().getVawg()).isNull();
        assertThat(summary.getCards().getTrainees()).isNull();
    }

    @Test
    @DisplayName("WEE: an unknown period counts the quarter, adds training modules, and rates are null without a denominator")
    void summarisesWee() {
        PillarEnrollmentMetricsDto enrollments = stubPillar("wee", 2, "WEE", enrollments(List.of(30, 31), Map.of()));
        stubNoHeaderExtras(2);
        when(programmeMetricsService.summariseSessions(2, List.of(30, 31), true, Q1_START, Q1_END))
                .thenReturn(SessionMetricsDto.builder().coverage(List.of()).build());
        when(weeMetricsService.countTrainees(enrollments.getEnrollmentIds()))
                .thenReturn(TraineeMetricsDto.builder().enrolled(2).completed(3).droppedOut(1).inWork(0).build());

        PillarSummaryResponseDto summary = service.summarisePillar("wee", "decade");

        assertThat(summary.getCards().getSessions().getPeriod()).isEqualTo("quarter");
        TraineesCardDto trainees = summary.getCards().getTrainees();
        assertThat(trainees.getCompletionRate()).isEqualTo(75);
        assertThat(trainees.getInWorkRate()).isZero();
        assertThat(summary.getCards().getCurriculum()).isNull();
    }

    @Test
    @DisplayName("WEE: all time has no date bounds, and no completions or exits means null rates")
    void nullRatesWithoutCompletions() {
        PillarEnrollmentMetricsDto enrollments = stubPillar("wee", 2, "WEE", enrollments(List.of(), Map.of()));
        stubNoHeaderExtras(2);
        when(programmeMetricsService.summariseSessions(2, List.of(), true, null, null))
                .thenReturn(SessionMetricsDto.builder().coverage(List.of()).build());
        when(weeMetricsService.countTrainees(enrollments.getEnrollmentIds())).thenReturn(TraineeMetricsDto.builder().build());

        TraineesCardDto trainees = service.summarisePillar("wee", "all").getCards().getTrainees();

        assertThat(trainees.getCompletionRate()).isNull();
        assertThat(trainees.getInWorkRate()).isNull();
    }

    @Test
    @DisplayName("WROs: no pipeline, no lead, no counties and no cards")
    void summarisesWros() {
        stubPillar("wros", 5, "WROS", enrollments(List.of(), Map.of()));
        stubNoHeaderExtras(5);

        PillarSummaryResponseDto summary = service.summarisePillar("wros", "quarter");

        assertThat(summary.getPipeline()).isNull();
        assertThat(summary.getPillar().getLeadName()).isNull();
        assertThat(summary.getEnrollments().getCounties()).isEmpty();
        assertThat(summary.getCards()).hasAllNullFieldsOrProperties();
        verifyNoInteractions(userDirectoryService, locationService, vawgMetricsService, weeMetricsService, programmeMetricsService);
    }

    @Test
    @DisplayName("an unknown or inactive pillar is not found")
    void unknownPillarIsNotFound() {
        when(pillarService.findActivePillarId("skilling")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.summarisePillar("skilling", null)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(enrollmentMetricsService);
    }

    private PillarEnrollmentMetricsDto stubPillar(final String route, final int id, final String code, final PillarEnrollmentMetricsDto enrollments) {
        when(pillarService.findActivePillarId(route)).thenReturn(Optional.of(id));
        when(pillarService.listPillars()).thenReturn(List.of(
                PillarSummaryDto.builder().id(99).code("OTHER").name("Other").active(true).build(),
                PillarSummaryDto.builder().id(id).code(code).name(code + " pillar").active(true).build()));
        when(enrollmentMetricsService.countLiveEnrollments(id)).thenReturn(enrollments);
        return enrollments;
    }

    private void stubNoHeaderExtras(final int pillarId) {
        when(pillarService.findLeadUserIdsById()).thenReturn(Map.of());
        when(pipelineService.findActivePipeline(pillarId)).thenReturn(Optional.empty());
        when(participantDirectoryService.findWardIds(any(), any())).thenReturn(Set.of());
        when(projectReadService.listEndingSoonest(pillarId, PillarSummaryQueryService.PROJECT_CARDS)).thenReturn(List.of());
    }

    private static PillarEnrollmentMetricsDto enrollments(final List<Integer> ids, final Map<Integer, Long> countsByStage) {
        return PillarEnrollmentMetricsDto.builder()
                .enrollmentIds(ids)
                .openEnrollmentIds(ids)
                .active(ids.size())
                .participantIds(Set.of(100, 101))
                .organisationIds(Set.of())
                .countsByStage(countsByStage)
                .build();
    }
}
