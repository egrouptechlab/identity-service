package com.egroup.creawmerl.reporting.mapper;

import com.egroup.creawmerl.pillars.vawg.dto.VawgCaseMetricsDto;
import com.egroup.creawmerl.pillars.wee.dto.TraineeMetricsDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentMetricsDto;
import com.egroup.creawmerl.platform.pillar.dto.PillarSummaryDto;
import com.egroup.creawmerl.platform.pipeline.dto.PipelineStagesResponseDto;
import com.egroup.creawmerl.platform.programmes.dto.CurriculumMetricsDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionCoverageDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionMetricsDto;
import com.egroup.creawmerl.reporting.dto.CurriculumBucketDto;
import com.egroup.creawmerl.reporting.dto.CurriculumCardDto;
import com.egroup.creawmerl.reporting.dto.FieldPillarSummaryDto;
import com.egroup.creawmerl.reporting.dto.PillarMetricDto;
import com.egroup.creawmerl.reporting.dto.PillarSummaryResponseDto;
import com.egroup.creawmerl.reporting.dto.ProjectCardDto;
import com.egroup.creawmerl.reporting.dto.ProjectResponseDto;
import com.egroup.creawmerl.reporting.dto.SessionSummaryDto;
import com.egroup.creawmerl.reporting.dto.SessionsCardDto;
import com.egroup.creawmerl.reporting.dto.SummaryCardsDto;
import com.egroup.creawmerl.reporting.dto.SummaryEnrollmentsDto;
import com.egroup.creawmerl.reporting.dto.SummaryPillarDto;
import com.egroup.creawmerl.reporting.dto.SummaryPipelineDto;
import com.egroup.creawmerl.reporting.dto.SummaryStageDto;
import com.egroup.creawmerl.reporting.dto.TraineesCardDto;
import com.egroup.creawmerl.reporting.dto.VawgCardDto;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** Builds the pillar summaries of the portal and the field app from the owners' counts. */
@Component
public class PillarSummaryMapper {

    /** The pillar of an active-pillar route, so its status is {@code ACTIVE}. */
    public SummaryPillarDto toPillar(final PillarSummaryDto pillar, final Integer leadUserId, final String leadName) {
        return SummaryPillarDto.builder()
                .id(pillar.getId())
                .code(pillar.getCode())
                .name(pillar.getName())
                .leadUserId(leadUserId)
                .leadName(leadName)
                .status(RecordStatus.ACTIVE.name())
                .build();
    }

    public SummaryPipelineDto toPipeline(final PipelineStagesResponseDto pipeline, final Map<Integer, Long> countsByStage) {
        return SummaryPipelineDto.builder()
                .id(pipeline.pipelineId())
                .name(pipeline.name())
                .stages(pipeline.stages().stream().map(stage -> SummaryStageDto.builder()
                        .id(stage.id())
                        .stepNo(stage.stepNo())
                        .name(stage.name())
                        .count(countsByStage.getOrDefault(stage.id(), 0L))
                        .build()).toList())
                .build();
    }

    public SummaryEnrollmentsDto toEnrollments(final PillarEnrollmentMetricsDto enrollments, final List<String> counties) {
        return SummaryEnrollmentsDto.builder()
                .total(enrollments.getTotal())
                .active(enrollments.getActive())
                .counties(counties)
                .build();
    }

    public ProjectCardDto toProjectCard(final ProjectResponseDto project) {
        return ProjectCardDto.builder()
                .id(project.getId())
                .name(project.getName())
                .pillarId(project.getPillarId())
                .donorName(project.getDonorName())
                .endDate(project.getEndDate())
                .applicationsCount(project.getApplicationsCount())
                .awardedTotal(project.getAwardedTotal())
                .reportsOverdue(project.getReportsOverdue())
                .build();
    }

    public VawgCardDto toVawgCard(final long survivors, final VawgCaseMetricsDto cases) {
        return VawgCardDto.builder()
                .survivors(survivors)
                .openCases(cases.getOpenCases())
                .concluded(cases.getConcluded())
                .counsellingSessions(cases.getCounsellingSessions())
                .counsellingThisQuarter(cases.getCounsellingThisQuarter())
                .openMediations(cases.getOpenMediations())
                .mediationsResolvedThisQuarter(cases.getMediationsResolvedThisQuarter())
                .build();
    }

    /** Topics planned are every coverage entry's topics; covered are those with a session in the period. */
    public SessionsCardDto toSessionsCard(final String period, final SessionMetricsDto sessions) {
        List<SessionCoverageDto> coverage = sessions.getCoverage();
        return SessionsCardDto.builder()
                .period(period)
                .summary(SessionSummaryDto.builder()
                        .sessionsHeld(sessions.getSessionsHeld())
                        .peopleReached(sessions.getPeopleReached())
                        .topicsCovered(coverage.stream().flatMap(entry -> entry.getTopics().stream()).filter(topic -> topic.getSessions() > 0).count())
                        .topicsPlanned(coverage.stream().mapToLong(entry -> entry.getTopics().size()).sum())
                        .activeTypes(coverage.size())
                        .build())
                .coverage(coverage)
                .build();
    }

    public CurriculumCardDto toCurriculumCard(final CurriculumMetricsDto curriculum) {
        return CurriculumCardDto.builder()
                .participants(curriculum.getParticipants())
                .buckets(List.of(toBucket("Not started", curriculum.getNotStarted()),
                        toBucket("In progress", curriculum.getInProgress()),
                        toBucket("Completed", curriculum.getCompleted())))
                .behind(curriculum.getBehind())
                .build();
    }

    public TraineesCardDto toTraineesCard(final TraineeMetricsDto trainees) {
        return TraineesCardDto.builder()
                .enrolled(trainees.getEnrolled())
                .completed(trainees.getCompleted())
                .droppedOut(trainees.getDroppedOut())
                .completionRate(percent(trainees.getCompleted(), trainees.getCompleted() + trainees.getDroppedOut()))
                .inWork(trainees.getInWork())
                .inWorkRate(percent(trainees.getInWork(), trainees.getCompleted()))
                .build();
    }

    public SummaryCardsDto toCards(final VawgCardDto vawg, final SessionsCardDto sessions, final CurriculumCardDto curriculum,
                                   final TraineesCardDto trainees) {
        return SummaryCardsDto.builder().vawg(vawg).sessions(sessions).curriculum(curriculum).trainees(trainees).build();
    }

    public PillarSummaryResponseDto toSummary(final SummaryPillarDto pillar, final SummaryPipelineDto pipeline,
                                              final SummaryEnrollmentsDto enrollments, final List<ProjectCardDto> projects,
                                              final SummaryCardsDto cards) {
        return PillarSummaryResponseDto.builder()
                .pillar(pillar)
                .pipeline(pipeline)
                .enrollments(enrollments)
                .projects(projects)
                .cards(cards)
                .build();
    }

    public PillarMetricDto toMetric(final String code, final long value) {
        return PillarMetricDto.builder().code(code).value(value).build();
    }

    public FieldPillarSummaryDto toFieldSummary(final int pillarId, final List<PillarMetricDto> metrics) {
        return FieldPillarSummaryDto.builder().pillarId(pillarId).metrics(metrics).build();
    }

    private static CurriculumBucketDto toBucket(final String label, final long count) {
        return CurriculumBucketDto.builder().label(label).count(count).build();
    }

    /** {@code part} of {@code whole} as a rounded percentage; null when {@code whole} is 0. */
    private static Integer percent(final long part, final long whole) {
        return whole == 0 ? null : (int) Math.round(part * 100.0 / whole);
    }
}
