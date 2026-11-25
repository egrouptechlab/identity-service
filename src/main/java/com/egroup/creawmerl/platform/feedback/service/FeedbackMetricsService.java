package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.dto.FeedbackSummaryDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackSummaryFiltersDto;
import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository.Scope;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackMetricsRepository.SessionRatingRow;
import com.egroup.creawmerl.platform.programmes.dto.SessionActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.service.ProgrammeMetricsService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.egroup.creawmerl.platform.feedback.service.FeedbackQueryService.NAIROBI;

/**
 * Feedback figures for a date range (default the current quarter in Nairobi), over the rows the caller
 * may read: session ratings per pillar and activity type, programme satisfaction, problems by category and
 * facility, follow-ups, and counts per channel. Every count is SQL in {@link FeedbackMetricsRepository}.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FeedbackMetricsService {

    private static final int MONTHS_PER_QUARTER = 3;

    private final FeedbackMetricsRepository metricsRepository;
    private final FeedbackAccess access;
    private final ProgrammeMetricsService programmeMetrics;
    private final Clock clock;

    public FeedbackSummaryDto summarise(final FeedbackSummaryFiltersDto filters) {
        LocalDate today = LocalDate.now(clock.withZone(NAIROBI));
        LocalDate quarterStart = today.withDayOfMonth(1)
                .withMonth((today.get(IsoFields.QUARTER_OF_YEAR) - 1) * MONTHS_PER_QUARTER + 1);
        LocalDate from = filters.getFrom() == null ? quarterStart : filters.getFrom();
        LocalDate to = filters.getTo() == null ? quarterStart.plusMonths(MONTHS_PER_QUARTER).minusDays(1) : filters.getTo();
        FeedbackQueryService.requireOrdered(from, to);

        PillarScope pillars = access.findReadScope();
        Scope scope = new Scope(pillars.all(), FeedbackQueryService.orNobody(pillars.pillarIds()), FeedbackQueryService.startOf(from),
                FeedbackQueryService.endOf(to), filters.getPillarId(), filters.getChannel() == null ? null : filters.getChannel().name());
        return new FeedbackSummaryDto(from, to,
                sessionRatings(metricsRepository.sumSessionRatings(scope)),
                metricsRepository.countSatisfaction(scope).stream()
                        .map(row -> new FeedbackSummaryDto.ProgrammeSatisfaction(row.pillarId(), share(row.satisfied(), row.count()), row.count()))
                        .toList(),
                metricsRepository.countProblems(scope).stream()
                        .map(row -> new FeedbackSummaryDto.Problem(row.categoryCode(), row.partnerInstitutionId(), row.count())).toList(),
                followUps(metricsRepository.summariseFollowUps(scope, clock.instant())),
                metricsRepository.countByChannel(scope).stream()
                        .map(row -> new FeedbackSummaryDto.ChannelCount(FeedbackChannel.valueOf(row.channel()), row.count())).toList());
    }

    /** Per-subject sums merged into one average per pillar and kind of subject; activity sessions also per activity type. */
    private List<FeedbackSummaryDto.SessionRating> sessionRatings(final List<SessionRatingRow> rows) {
        List<Integer> sessionIds = rows.stream().filter(row -> FeedbackSubject.ACTIVITY_SESSION.name().equals(row.subjectType()))
                .map(SessionRatingRow::subjectId).filter(Objects::nonNull).distinct().toList();
        Map<Integer, SessionActivityTypeDto> types = programmeMetrics.findSessionActivityTypes(sessionIds);
        Map<RatingGroup, RatingTotal> totals = new LinkedHashMap<>();
        for (SessionRatingRow row : rows) {
            FeedbackSubject subject = row.subjectType() == null ? null : FeedbackSubject.valueOf(row.subjectType());
            SessionActivityTypeDto type = subject == FeedbackSubject.ACTIVITY_SESSION ? types.get(row.subjectId()) : null;
            RatingGroup group = new RatingGroup(row.pillarId(), subject, type == null ? null : type.activityTypeId(),
                    type == null ? null : type.activityTypeName());
            totals.merge(group, new RatingTotal(row.ratingSum(), row.count()), RatingTotal::plus);
        }
        return totals.entrySet().stream().map(entry -> new FeedbackSummaryDto.SessionRating(entry.getKey().pillarId(),
                entry.getKey().subject(), entry.getKey().activityTypeId(), entry.getKey().activityTypeName(),
                entry.getValue().average(), entry.getValue().count())).toList();
    }

    /** Ratings of one pillar and kind of subject, and for activity sessions one activity type. */
    private record RatingGroup(Integer pillarId, FeedbackSubject subject, Integer activityTypeId, String activityTypeName) {
    }

    private record RatingTotal(long sum, long count) {

        RatingTotal plus(final RatingTotal other) {
            return new RatingTotal(sum + other.sum, count + other.count);
        }

        double average() {
            return (double) sum / count;
        }
    }

    private static FeedbackSummaryDto.FollowUps followUps(final FeedbackMetricsRepository.FollowUpRow row) {
        return new FeedbackSummaryDto.FollowUps(row.open(), row.oldestOpenDays(), row.averageDaysToResolve());
    }

    private static double share(final long part, final long whole) {
        return whole == 0 ? 0 : (double) part / whole;
    }
}
