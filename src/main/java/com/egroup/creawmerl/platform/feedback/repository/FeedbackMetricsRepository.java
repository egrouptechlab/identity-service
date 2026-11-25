package com.egroup.creawmerl.platform.feedback.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.List;

/**
 * The feedback summary's counts, in SQL over {@code feedback} and {@code feedback_follow_up} only. Every
 * query covers active rows submitted in {@code [from, to)} whose pillar is in the caller's scope (or that
 * have no pillar), optionally one pillar and one channel.
 */
@Repository
@RequiredArgsConstructor
public class FeedbackMetricsRepository {

    private static final String SCOPE = """
             f.is_deleted = 0 and f.status = 'ACTIVE'
              and f.submitted_at >= :from and f.submitted_at < :to
              and (:allPillars = 1 or f.pillar_id is null or f.pillar_id in (:pillarIds))
              and (:pillarId is null or f.pillar_id = :pillarId)
              and (:channel is null or f.source_channel = :channel)
            """;

    private final NamedParameterJdbcTemplate jdbc;

    /** The scope every summary query shares. */
    public record Scope(boolean allPillars, Collection<Integer> pillarIds, Instant from, Instant to, Integer pillarId, String channel) {

        MapSqlParameterSource parameters() {
            return new MapSqlParameterSource()
                    .addValue("allPillars", allPillars ? 1 : 0)
                    .addValue("pillarIds", pillarIds)
                    .addValue("from", Timestamp.from(from))
                    .addValue("to", Timestamp.from(to))
                    .addValue("pillarId", pillarId)
                    .addValue("channel", channel);
        }
    }

    /** Ratings per pillar and subject (an activity session, a training, a VAWG session or case). */
    public record SessionRatingRow(Integer pillarId, String subjectType, Integer subjectId, long ratingSum, long count) {
    }

    public record SatisfactionRow(Integer pillarId, long satisfied, long count) {
    }

    public record ProblemRow(String categoryCode, Integer partnerInstitutionId, long count) {
    }

    public record FollowUpRow(long open, Long oldestOpenDays, Double averageDaysToResolve) {
    }

    public record ChannelRow(String channel, long count) {
    }

    public List<SessionRatingRow> sumSessionRatings(final Scope scope) {
        return jdbc.query("""
                select f.pillar_id, f.subject_type, f.subject_id, sum(f.rating) as rating_sum, count(*) as n
                from feedback f
                where f.feedback_type = 'SESSION_RATING' and f.rating is not null and""" + SCOPE + """
                group by f.pillar_id, f.subject_type, f.subject_id
                """, scope.parameters(), (rs, row) -> new SessionRatingRow((Integer) rs.getObject("pillar_id"),
                rs.getString("subject_type"), (Integer) rs.getObject("subject_id"), rs.getLong("rating_sum"), rs.getLong("n")));
    }

    /** Programme feedback per pillar, and how many rated 1–2 (satisfied). */
    public List<SatisfactionRow> countSatisfaction(final Scope scope) {
        return jdbc.query("""
                select f.pillar_id, sum(case when f.rating <= 2 then 1 else 0 end) as satisfied, count(*) as n
                from feedback f
                where f.feedback_type = 'PROGRAMME_FEEDBACK' and f.rating is not null and""" + SCOPE + """
                group by f.pillar_id
                """, scope.parameters(), (rs, row) -> new SatisfactionRow((Integer) rs.getObject("pillar_id"),
                rs.getLong("satisfied"), rs.getLong("n")));
    }

    public List<ProblemRow> countProblems(final Scope scope) {
        return jdbc.query("""
                select f.category_code, f.partner_institution_id, count(*) as n
                from feedback f
                where f.feedback_type = 'ACCESS_CHALLENGE' and""" + SCOPE + """
                group by f.category_code, f.partner_institution_id
                order by n desc
                """, scope.parameters(), (rs, row) -> new ProblemRow(rs.getString("category_code"),
                (Integer) rs.getObject("partner_institution_id"), rs.getLong("n")));
    }

    /** Open follow-ups, the oldest open one's age in days at {@code now}, and the average days to resolve. */
    public FollowUpRow summariseFollowUps(final Scope scope, final Instant now) {
        return jdbc.queryForObject("""
                select sum(case when u.status in ('NEW', 'IN_PROGRESS') then 1 else 0 end) as open_count,
                       max(case when u.status in ('NEW', 'IN_PROGRESS') then timestampdiff(day, f.submitted_at, :now) end) as oldest_days,
                       avg(case when u.resolved_at is not null then timestampdiff(hour, f.submitted_at, u.resolved_at) / 24 end) as avg_days
                from feedback_follow_up u
                join feedback f on f.id = u.feedback_id
                where u.is_deleted = 0 and""" + SCOPE,
                scope.parameters().addValue("now", Timestamp.from(now)), (rs, row) -> new FollowUpRow(rs.getLong("open_count"),
                        (Long) rs.getObject("oldest_days", Long.class), (Double) rs.getObject("avg_days", Double.class)));
    }

    public List<ChannelRow> countByChannel(final Scope scope) {
        return jdbc.query("""
                select f.source_channel, count(*) as n
                from feedback f
                where""" + SCOPE + """
                group by f.source_channel
                """, scope.parameters(), (rs, row) -> new ChannelRow(rs.getString("source_channel"), rs.getLong("n")));
    }
}
