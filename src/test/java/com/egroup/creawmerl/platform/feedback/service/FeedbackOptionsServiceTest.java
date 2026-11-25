package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.pillars.vawg.dto.VawgServiceItemDto;
import com.egroup.creawmerl.pillars.vawg.dto.VawgServiceKind;
import com.egroup.creawmerl.pillars.vawg.service.VawgServiceHistoryQueryService;
import com.egroup.creawmerl.pillars.wee.dto.RecentTrainingDto;
import com.egroup.creawmerl.pillars.wee.service.TrainingEnrollmentQueryService;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.feedback.dto.CallerContextDto;
import com.egroup.creawmerl.platform.feedback.dto.CallerSession;
import com.egroup.creawmerl.platform.feedback.dto.ChannelRef;
import com.egroup.creawmerl.platform.feedback.dto.ChannelSessionItemDto;
import com.egroup.creawmerl.platform.feedback.dto.RatedSubject;
import com.egroup.creawmerl.platform.feedback.mapper.FeedbackChannelMapper;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackRepository;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.service.participant.CallerIdentificationService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.dto.AttendedSessionDto;
import com.egroup.creawmerl.platform.programmes.dto.ChannelGroupDto;
import com.egroup.creawmerl.platform.programmes.service.ProgrammeChannelQueryService;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FeedbackOptionsService: a caller's context for the channels service")
class FeedbackOptionsServiceTest {

    private static final int VAWG = 1;
    private static final int WEE = 2;
    private static final int SRHR = 3;
    private static final int WROS = 5;
    private static final int PARTICIPANT = 7;
    private static final String TOKEN = "ct_9f2abc";
    private static final String KEY = RedisKeys.channelCaller(Hashing.hashSha256(TOKEN));
    /** 01:00 on 8 Nov in Nairobi: the 60-day window starts on 9 Sep. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-07T22:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate SINCE = LocalDate.of(2026, 9, 9);

    @Mock
    private RedisUtil redis;
    @Mock
    private CallerIdentificationService callerIdentification;
    @Mock
    private LiveEnrollmentService liveEnrollmentService;
    @Mock
    private PillarService pillarService;
    @Mock
    private ProgrammeChannelQueryService programmeQuery;
    @Mock
    private TrainingEnrollmentQueryService trainingQuery;
    @Mock
    private VawgServiceHistoryQueryService vawgQuery;
    @Mock
    private FeedbackRepository feedbackRepository;

    private CallerTokenService callerTokens;
    private FeedbackOptionsService service;

    @BeforeEach
    void setUp() {
        callerTokens = new CallerTokenService(redis, ChannelTestData.PROPERTIES);
        service = new FeedbackOptionsService(callerTokens, callerIdentification, liveEnrollmentService, pillarService, programmeQuery,
                trainingQuery, vawgQuery, feedbackRepository, new FeedbackChannelMapper(), ChannelTestData.PROPERTIES, CLOCK);
        when(redis.get(KEY)).thenReturn(JsonUtils.toJson(new CallerSession(PARTICIPANT, IdentifiedBy.PHONE, Map.of())));
        when(redis.ttl(KEY)).thenReturn(Duration.ofHours(23));
        when(callerIdentification.findCountyId(PARTICIPANT)).thenReturn(Optional.of(4));
        when(pillarService.findCodesById()).thenReturn(Map.of(VAWG, "VAWG", WEE, "WEE", SRHR, "SRHR", WROS, "WROS"));
        when(pillarService.findNamesById()).thenReturn(Map.of(VAWG, "Violence Against Women & Girls", WEE, "Women's Economic Empowerment",
                SRHR, "Sexual & Reproductive Health & Rights", WROS, "Women's Rights Organisations"));
        when(liveEnrollmentService.findLiveEnrolments(List.of(PARTICIPANT))).thenReturn(Map.of(PARTICIPANT, List.of(
                enrolment(41, VAWG, "ACTIVE"), enrolment(52, WEE, "OPEN"))));
        when(programmeQuery.findCurrentGroups(PARTICIPANT)).thenReturn(List.of(
                new ChannelGroupDto(31, SRHR, "Kibera Young Mothers Club", "MENTORSHIP", "Mentorship", "ACTIVE"),
                new ChannelGroupDto(32, WEE, "Soko Women Traders", "BUSINESS_SKILLS", "Business skills", "ACTIVE")));
        when(programmeQuery.findAttendedSessions(PARTICIPANT, SINCE)).thenReturn(List.of());
        when(trainingQuery.findRecentTrainings(anyCollection(), eq(SINCE))).thenReturn(List.of());
        when(vawgQuery.findRecentServices(anyCollection(), eq(SINCE))).thenReturn(List.of());
        when(feedbackRepository.findRatedSubjects(PARTICIPANT)).thenReturn(List.of());
    }

    private static ParticipantEnrolmentDto enrolment(final int id, final int pillarId, final String status) {
        return ParticipantEnrolmentDto.builder().id(id).pillarId(pillarId).status(status).build();
    }

    private static AttendedSessionDto attended(final int id, final int pillarId, final LocalDate date, final Integer groupId,
                                               final String groupTypeCode) {
        return new AttendedSessionDto(id, pillarId, null, date, "ACTIVE", groupId, groupId == null ? null : "Kibera Young Mothers Club",
                groupTypeCode, "Health club", "Contraception choices", "Kibera hall");
    }

    @Test
    @DisplayName("programmes are the live enrolments and current groups, each with a configured label, the pillar's name and its status")
    void programmes() {
        CallerContextDto context = service.buildContext(TOKEN);

        assertThat(context.countyId()).isEqualTo(4);
        assertThat(context.programmes()).extracting("kind", "pillarCode", "labelCode", "name", "typeCode", "typeName", "status")
                .containsExactlyInAnyOrder(
                        tuple("ENROLMENT", "VAWG", "VAWG_PROGRAMME", "Violence Against Women & Girls", null, null, "ACTIVE"),
                        tuple("ENROLMENT", "WEE", "WEE_PROGRAMME", "Women's Economic Empowerment", null, null, "OPEN"),
                        tuple("GROUP", "SRHR", "GROUP_MENTORSHIP", "Kibera Young Mothers Club", "MENTORSHIP", "Mentorship", "ACTIVE"),
                        tuple("GROUP", "WEE", "WEE_GROUP", "Soko Women Traders", "BUSINESS_SKILLS", "Business skills", "ACTIVE"));
    }

    @Test
    @DisplayName("an enrolment in a pillar with no configured label (WROS) is left out")
    void unlabelledPillar() {
        when(liveEnrollmentService.findLiveEnrolments(List.of(PARTICIPANT))).thenReturn(Map.of(PARTICIPANT, List.of(enrolment(61, WROS, "ACTIVE"))));

        assertThat(service.buildContext(TOKEN).programmes()).extracting("pillarCode").doesNotContain("WROS");
    }

    @Test
    @DisplayName("sessions, trainings and VAWG services from the window, labelled by group type, pillar or VAWG support, newest first")
    void sessions() {
        when(programmeQuery.findAttendedSessions(PARTICIPANT, SINCE)).thenReturn(List.of(
                attended(9921, SRHR, LocalDate.of(2026, 10, 14), 31, "MENTORSHIP"),
                attended(9922, WEE, LocalDate.of(2026, 10, 16), null, null)));
        when(trainingQuery.findRecentTrainings(Set.of(52), SINCE)).thenReturn(List.of(
                new RecentTrainingDto(77, 52, "Tailoring", LocalDate.of(2026, 6, 1), "ongoing")));
        when(vawgQuery.findRecentServices(Set.of(41), SINCE)).thenReturn(List.of(
                new VawgServiceItemDto(VawgServiceKind.COUNSELLING_SESSION, 301, 41, LocalDate.of(2026, 10, 12), "ACTIVE", "PSYCHOLOGICAL_FIRST_AID")));

        List<ChannelSessionItemDto> sessions = service.buildContext(TOKEN).sessions();

        assertThat(sessions).extracting("kind", "pillarCode", "labelCode", "date", "serviceType", "groupName", "topicName", "courseName")
                .containsExactly(
                        tuple("ACTIVITY_SESSION", "WEE", "WEE_SESSION", LocalDate.of(2026, 10, 16), null, null, "Contraception choices", null),
                        tuple("ACTIVITY_SESSION", "SRHR", "GROUP_MENTORSHIP", LocalDate.of(2026, 10, 14), null, "Kibera Young Mothers Club",
                                "Contraception choices", null),
                        tuple("COUNSELLING_SESSION", "VAWG", "VAWG_SUPPORT", LocalDate.of(2026, 10, 12), "PSYCHOLOGICAL_FIRST_AID", null, null, null),
                        tuple("TRAINING_ENROLLMENT", "WEE", "WEE_TRAINING", LocalDate.of(2026, 6, 1), null, null, null, "Tailoring"));
    }

    @Test
    @DisplayName("an item the participant already rated is left out")
    void alreadyRated() {
        when(vawgQuery.findRecentServices(Set.of(41), SINCE)).thenReturn(List.of(
                new VawgServiceItemDto(VawgServiceKind.COUNSELLING_SESSION, 301, 41, LocalDate.of(2026, 10, 12), "ACTIVE", "PSYCHOLOGICAL_FIRST_AID"),
                new VawgServiceItemDto(VawgServiceKind.COURT_SESSION, 81, 41, LocalDate.of(2026, 10, 2), "ACTIVE", "HEARING")));
        when(feedbackRepository.findRatedSubjects(PARTICIPANT)).thenReturn(List.of(new RatedSubject(FeedbackSubject.COUNSELLING_SESSION, 301)));

        assertThat(service.buildContext(TOKEN).sessions()).extracting("kind").containsExactly("COURT_SESSION");
    }

    @Test
    @DisplayName("each list holds at most 20 items")
    void capped() {
        when(programmeQuery.findAttendedSessions(PARTICIPANT, SINCE)).thenReturn(IntStream.range(0, 25)
                .mapToObj(day -> attended(9000 + day, SRHR, SINCE.plusDays(day), 31, "MENTORSHIP")).toList());

        List<ChannelSessionItemDto> sessions = service.buildContext(TOKEN).sessions();

        assertThat(sessions).hasSize(20);
        assertThat(sessions.getFirst().date()).isEqualTo(SINCE.plusDays(24));
    }

    @Test
    @DisplayName("every item's ref is stored for this caller, resolving to what it names")
    void refsStored() {
        when(vawgQuery.findRecentServices(Set.of(41), SINCE)).thenReturn(List.of(
                new VawgServiceItemDto(VawgServiceKind.COUNSELLING_SESSION, 301, 41, LocalDate.of(2026, 10, 12), "ACTIVE", "PSYCHOLOGICAL_FIRST_AID")));

        CallerContextDto context = service.buildContext(TOKEN);

        ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
        verify(redis).setIfPresent(eq(KEY), stored.capture(), any());
        Map<String, ChannelRef> refs = JsonUtils.fromJson(stored.getValue(), CallerSession.class).orElseThrow().refs();
        assertThat(refs.get(context.sessions().getFirst().ref()))
                .isEqualTo(ChannelRef.subject(FeedbackSubject.COUNSELLING_SESSION, 301, VAWG, 41, null));
        assertThat(refs).containsEntry(context.programmes().stream().filter(item -> "GROUP".equals(item.kind()) && "SRHR".equals(item.pillarCode()))
                .findFirst().orElseThrow().ref(), ChannelRef.group(31, SRHR));
        assertThat(refs).hasSize(context.programmes().size() + context.sessions().size());
    }
}
