package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.dto.FeedbackSummaryDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackSummaryFiltersDto;
import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository.ChannelRow;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository.FollowUpRow;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository.ProblemRow;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository.SatisfactionRow;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository.Scope;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository.SessionRatingRow;
import com.egroup.creawmerl.platform.programmes.dto.SessionActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.service.ProgrammeMetricsService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.security.PermissionCode;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FeedbackMetricsService: the feedback summary")
class FeedbackMetricsServiceTest {

    private static final int WEE = 2;
    private static final int SRHR = 3;
    private static final Instant NOW = Instant.parse("2026-11-07T08:00:00Z");

    @Mock
    private FeedbackMetricsRepository metricsRepository;
    @Mock
    private PermissionEvaluator permissionEvaluator;
    @Mock
    private ProgrammeMetricsService programmeMetrics;

    private FeedbackMetricsService service;

    @BeforeEach
    void setUp() {
        service = new FeedbackMetricsService(metricsRepository, new FeedbackAccess(permissionEvaluator), programmeMetrics,
                Clock.fixed(NOW, ZoneOffset.UTC));
        when(permissionEvaluator.findPillarsWith(any())).thenReturn(PillarScope.ALL);
        when(metricsRepository.sumSessionRatings(any())).thenReturn(List.of());
        when(metricsRepository.countSatisfaction(any())).thenReturn(List.of());
        when(metricsRepository.countProblems(any())).thenReturn(List.of());
        when(metricsRepository.summariseFollowUps(any(), any())).thenReturn(new FollowUpRow(0, null, null));
        when(metricsRepository.countByChannel(any())).thenReturn(List.of());
        when(programmeMetrics.findSessionActivityTypes(anyCollection())).thenReturn(Map.of());
    }

    private Scope scopeAsked() {
        ArgumentCaptor<Scope> scope = ArgumentCaptor.forClass(Scope.class);
        verify(metricsRepository).countByChannel(scope.capture());
        return scope.getValue();
    }

    @Test
    @DisplayName("with no dates, the current quarter in Nairobi time; the caller's pillars bound every figure")
    void defaultQuarterAndScope() {
        when(permissionEvaluator.findPillarsWith(PermissionCode.FEEDBACK_READ)).thenReturn(new PillarScope(false, Set.of(WEE)));

        FeedbackSummaryDto summary = service.summarise(new FeedbackSummaryFiltersDto());

        assertThat(summary.from()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(summary.to()).isEqualTo(LocalDate.of(2026, 12, 31));
        Scope scope = scopeAsked();
        assertThat(scope.allPillars()).isFalse();
        assertThat(scope.pillarIds()).containsExactly(WEE);
        assertThat(scope.from()).isEqualTo(Instant.parse("2026-09-30T21:00:00Z"));
        assertThat(scope.to()).isEqualTo(Instant.parse("2026-12-31T21:00:00Z"));
    }

    @Test
    @DisplayName("a pillar and a channel narrow every figure")
    void pillarAndChannel() {
        FeedbackSummaryFiltersDto filters = new FeedbackSummaryFiltersDto();
        filters.setPillarId(SRHR);
        filters.setChannel(FeedbackChannel.USSD);

        service.summarise(filters);

        assertThat(scopeAsked().pillarId()).isEqualTo(SRHR);
        assertThat(scopeAsked().channel()).isEqualTo("USSD");
    }

    @Test
    @DisplayName("ratings are averaged per pillar and what was rated; activity sessions also by activity type")
    void sessionRatingsByType() {
        when(metricsRepository.sumSessionRatings(any())).thenReturn(List.of(new SessionRatingRow(SRHR, "ACTIVITY_SESSION", 81, 9, 2),
                new SessionRatingRow(SRHR, "ACTIVITY_SESSION", 82, 4, 1), new SessionRatingRow(WEE, "TRAINING_ENROLLMENT", 7, 5, 1),
                new SessionRatingRow(1, "COUNSELLING_SESSION", 301, 5, 1), new SessionRatingRow(1, "COUNSELLING_SESSION", 302, 3, 1)));
        when(programmeMetrics.findSessionActivityTypes(List.of(81, 82))).thenReturn(Map.of(81, new SessionActivityTypeDto(5, "Health club"),
                82, new SessionActivityTypeDto(5, "Health club")));

        FeedbackSummaryDto summary = service.summarise(new FeedbackSummaryFiltersDto());

        assertThat(summary.sessionRatings()).extracting(FeedbackSummaryDto.SessionRating::pillarId, FeedbackSummaryDto.SessionRating::subjectType,
                FeedbackSummaryDto.SessionRating::activityTypeId, FeedbackSummaryDto.SessionRating::activityTypeName, FeedbackSummaryDto.SessionRating::count)
                .containsExactlyInAnyOrder(tuple(SRHR, FeedbackSubject.ACTIVITY_SESSION, 5, "Health club", 3L),
                        tuple(WEE, FeedbackSubject.TRAINING_ENROLLMENT, null, null, 1L),
                        tuple(1, FeedbackSubject.COUNSELLING_SESSION, null, null, 2L));
        assertThat(summary.sessionRatings()).filteredOn(rating -> rating.pillarId() == SRHR).singleElement()
                .satisfies(rating -> assertThat(rating.average()).isEqualTo(13.0 / 3));
    }

    @Test
    @DisplayName("programme satisfaction is the share rated 1–2; problems, follow-ups and channels come through as counted")
    void otherFigures() {
        when(metricsRepository.countSatisfaction(any())).thenReturn(List.of(new SatisfactionRow(WEE, 3, 4)));
        when(metricsRepository.countProblems(any())).thenReturn(List.of(new ProblemRow("WAITED_TOO_LONG", 12, 9)));
        when(metricsRepository.summariseFollowUps(any(), any())).thenReturn(new FollowUpRow(14, 6L, 2.4));
        when(metricsRepository.countByChannel(any())).thenReturn(List.of(new ChannelRow("USSD", 210)));

        FeedbackSummaryDto summary = service.summarise(new FeedbackSummaryFiltersDto());

        assertThat(summary.programmeSatisfaction()).containsExactly(new FeedbackSummaryDto.ProgrammeSatisfaction(WEE, 0.75, 4));
        assertThat(summary.problems()).containsExactly(new FeedbackSummaryDto.Problem("WAITED_TOO_LONG", 12, 9));
        assertThat(summary.followUps()).isEqualTo(new FeedbackSummaryDto.FollowUps(14, 6L, 2.4));
        assertThat(summary.byChannel()).containsExactly(new FeedbackSummaryDto.ChannelCount(FeedbackChannel.USSD, 210));
        verify(metricsRepository).summariseFollowUps(any(), any());
    }
}
