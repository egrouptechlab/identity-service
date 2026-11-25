package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.programmes.dto.CoverageTopicDto;
import com.egroup.creawmerl.platform.programmes.dto.CurriculumMetricsDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionCoverageDto;
import com.egroup.creawmerl.platform.programmes.dto.SessionMetricsDto;
import com.egroup.creawmerl.platform.programmes.mapper.ProgrammeMetricsMapper;
import com.egroup.creawmerl.platform.programmes.model.ActivityTopic;
import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTopicRepository;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTypeRepository;
import com.egroup.creawmerl.platform.programmes.repository.OtherTopicDeliveryRow;
import com.egroup.creawmerl.platform.programmes.repository.ParticipantAttendanceRow;
import com.egroup.creawmerl.platform.programmes.repository.ProgrammeMetricsRepository;
import com.egroup.creawmerl.platform.programmes.repository.TopicDeliveryRow;
import com.egroup.creawmerl.platform.programmes.repository.TrainingDeliveryRow;
import com.egroup.creawmerl.shared.config.ConfigListItem;
import com.egroup.creawmerl.shared.config.ReferenceProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProgrammeMetricsService: session and curriculum counts of the pillar summaries")
class ProgrammeMetricsServiceTest {

    private static final int SRHR = 3;
    private static final int WEE = 2;
    private static final LocalDate FROM = LocalDate.of(2026, 10, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 31);
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 31);
    private static final List<Integer> LIVE = List.of(70, 71);

    @Mock private ProgrammeMetricsRepository metricsRepository;
    @Mock private ActivityTypeRepository typeRepository;
    @Mock private ActivityTopicRepository topicRepository;

    private ProgrammeMetricsService service;

    @BeforeEach
    void setUp() {
        ReferenceProperties properties = new ReferenceProperties(Map.of(
                "WEE_TRAINING_MODULE", List.of(
                        new ConfigListItem("BUSINESS_SKILLS", "Business skills", 2, true, null),
                        new ConfigListItem("FINANCIAL_LITERACY", "Financial literacy", 1, true, null),
                        new ConfigListItem("RETIRED", "Retired module", 3, false, null)),
                "WEE_TRAINING_TOPIC", List.of(
                        new ConfigListItem("RECORD_KEEPING", "Record keeping", 2, true, "FINANCIAL_LITERACY"),
                        new ConfigListItem("BUDGETING", "Budgeting", 1, true, "FINANCIAL_LITERACY"),
                        new ConfigListItem("OLD_TOPIC", "Old topic", 3, false, "FINANCIAL_LITERACY"),
                        new ConfigListItem("PRICING", "Pricing", 1, true, "BUSINESS_SKILLS"))));
        service = new ProgrammeMetricsService(metricsRepository, typeRepository, topicRepository, properties, new ProgrammeMetricsMapper());
    }

    @Test
    @DisplayName("coverage lists each active type's active topics with their sessions, and its sessions without a topic")
    void coverageByActivityType() {
        stubCurriculum(SRHR);
        when(metricsRepository.countSessions(SRHR, LIVE, FROM, TO)).thenReturn(5L);
        when(metricsRepository.countPeopleReached(SRHR, LIVE, FROM, TO)).thenReturn(12L);
        when(metricsRepository.findTopicDeliveries(SRHR, LIVE, FROM, TO)).thenReturn(List.of(new TopicDeliveryRow(21, 3, LocalDate.of(2026, 10, 20))));
        when(metricsRepository.findOtherTopicDeliveries(SRHR, LIVE, FROM, TO)).thenReturn(List.of(new OtherTopicDeliveryRow(10, "Open forum", 2, LocalDate.of(2026, 10, 5))));

        SessionMetricsDto sessions = service.summariseSessions(SRHR, LIVE, false, FROM, TO);

        assertThat(sessions.getSessionsHeld()).isEqualTo(5);
        assertThat(sessions.getPeopleReached()).isEqualTo(12);
        SessionCoverageDto talks = sessions.getCoverage().getFirst();
        assertThat(talks.getActivityTypeId()).isEqualTo(10);
        assertThat(talks.getTopics()).extracting(CoverageTopicDto::getTopicId, CoverageTopicDto::getSessions, CoverageTopicDto::getLastDelivered)
                .containsExactly(tuple(21, 3L, LocalDate.of(2026, 10, 20)),
                        tuple(22, 0L, null));
        assertThat(talks.getOtherTopics()).singleElement().satisfies(other -> {
            assertThat(other.getName()).isEqualTo("Open forum");
            assertThat(other.getSessions()).isEqualTo(2);
        });
    }

    @Test
    @DisplayName("WEE coverage adds each active training module, in list order, with its active topics")
    void coverageByTrainingModule() {
        when(typeRepository.findByPillarIdAndStatusAndDeletedFalseOrderByNameAscIdAsc(WEE, "ACTIVE")).thenReturn(List.of());
        when(metricsRepository.findTrainingDeliveries(WEE, LIVE, FROM, TO)).thenReturn(List.of(
                new TrainingDeliveryRow("FINANCIAL_LITERACY", "BUDGETING", 4, LocalDate.of(2026, 10, 9)),
                new TrainingDeliveryRow("FINANCIAL_LITERACY", null, 1, LocalDate.of(2026, 10, 2))));

        List<SessionCoverageDto> coverage = service.summariseSessions(WEE, LIVE, true, FROM, TO).getCoverage();

        assertThat(coverage).extracting(SessionCoverageDto::getName).containsExactly("Financial literacy", "Business skills");
        assertThat(coverage.getFirst().getActivityTypeId()).isNull();
        assertThat(coverage.getFirst().getTopics()).extracting(CoverageTopicDto::getName, CoverageTopicDto::getSequenceNo, CoverageTopicDto::getSessions)
                .containsExactly(tuple("Budgeting", 1, 4L),
                        tuple("Record keeping", 2, 0L));
        assertThat(coverage.getFirst().getTopics()).allSatisfy(topic -> assertThat(topic.getTopicId()).isNull());
        assertThat(coverage.getFirst().getOtherTopics()).isEmpty();
    }

    @Test
    @DisplayName("curriculum places participants by planned topics attended; behind = in progress with nothing in 30 days")
    void curriculumBuckets() {
        stubCurriculum(SRHR);
        when(metricsRepository.findParticipantAttendance(eq(SRHR), eq(LIVE), anyCollection())).thenReturn(List.of(
                new ParticipantAttendanceRow(1, 2, TODAY.minusDays(3)),
                new ParticipantAttendanceRow(2, 1, TODAY.minusDays(31)),
                new ParticipantAttendanceRow(3, 1, TODAY.minusDays(30)),
                new ParticipantAttendanceRow(4, 0, TODAY.minusDays(40)),
                new ParticipantAttendanceRow(99, 2, TODAY)));

        CurriculumMetricsDto curriculum = service.countCurriculum(SRHR, LIVE, Set.of(1, 2, 3, 4, 5), TODAY);

        assertThat(curriculum.getParticipants()).isEqualTo(5);
        assertThat(curriculum.getCompleted()).isEqualTo(1);
        assertThat(curriculum.getInProgress()).isEqualTo(2);
        assertThat(curriculum.getNotStarted()).isEqualTo(2);
        assertThat(curriculum.getBehind()).isEqualTo(1);
    }

    private void stubCurriculum(final int pillarId) {
        ActivityType talks = new ActivityType();
        talks.setId(10);
        talks.setName("Health talks");
        when(typeRepository.findByPillarIdAndStatusAndDeletedFalseOrderByNameAscIdAsc(pillarId, "ACTIVE")).thenReturn(List.of(talks));
        when(topicRepository.findByActivityTypeIdInAndStatusAndDeletedFalseOrderBySequenceNoAscIdAsc(List.of(10), "ACTIVE"))
                .thenReturn(List.of(topic(21, "Consent", 1), topic(22, "Contraception", 2)));
    }

    private static ActivityTopic topic(final int id, final String name, final int sequenceNo) {
        ActivityTopic topic = new ActivityTopic();
        topic.setId(id);
        topic.setActivityTypeId(10);
        topic.setName(name);
        topic.setSequenceNo(sequenceNo);
        return topic;
    }

    @Test
    @DisplayName("each session's activity type comes from the sessions asked for")
    void sessionActivityTypes() {
        when(metricsRepository.findActivityTypes(List.of(81, 82))).thenReturn(Map.of(81, new SessionActivityTypeDto(5, "Health club")));

        assertThat(service.findSessionActivityTypes(List.of(81, 82))).containsOnly(Map.entry(81, new SessionActivityTypeDto(5, "Health club")));
    }

    @Test
    @DisplayName("no sessions asked for: nothing is read")
    void noSessions() {
        assertThat(service.findSessionActivityTypes(List.of())).isEmpty();
        verifyNoInteractions(metricsRepository);
    }
}
