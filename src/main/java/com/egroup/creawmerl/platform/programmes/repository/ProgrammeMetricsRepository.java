package com.egroup.creawmerl.platform.programmes.repository;

import com.egroup.creawmerl.platform.programmes.dto.SessionActivityTypeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregate counts of a pillar's live sessions and their attendance, between two dates ({@code null} for no bound).
 * A session tied to an enrolment counts only under the live {@code enrollmentIds} passed. A person on attendance is
 * its participant, else its group member's participant, else the group member, else the walk-in's name.
 */
@Repository
@RequiredArgsConstructor
public class ProgrammeMetricsRepository {

    /** Matches no row: {@code in ()} isn't valid SQL. */
    private static final int NO_ROW = 0;

    private static final String LIVE_SESSIONS_IN_PERIOD = """
            s.pillar_id = :pillarId and s.is_deleted = false
            and (s.enrollment_id is null or s.enrollment_id in (:enrollmentIds))
            and (:from is null or s.session_date >= :from) and (:to is null or s.session_date <= :to)
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public long countSessions(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        Long count = jdbc.queryForObject("select count(*) from activity_session s where " + LIVE_SESSIONS_IN_PERIOD,
                period(pillarId, enrollmentIds, from, to), Long.class);
        return count == null ? 0 : count;
    }

    public long countPeopleReached(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        Long count = jdbc.queryForObject("""
                select count(*) from (
                    select distinct coalesce(a.participant_id, m.participant_id) participant_id,
                           case when a.participant_id is null and m.participant_id is null then a.group_member_id end member_id,
                           case when a.participant_id is null and a.group_member_id is null then lower(trim(a.attendee_name)) end walk_in_name
                    from activity_attendance a
                    join activity_session s on s.id = a.session_id
                    left join programme_group_member m on m.id = a.group_member_id
                    where a.is_deleted = false and
                """ + LIVE_SESSIONS_IN_PERIOD + ") people", period(pillarId, enrollmentIds, from, to), Long.class);
        return count == null ? 0 : count;
    }

    public List<TopicDeliveryRow> findTopicDeliveries(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        return jdbc.query("""
                select s.activity_topic_id, count(*) sessions, max(s.session_date) last_delivered
                from activity_session s
                where s.activity_topic_id is not null and
                """ + LIVE_SESSIONS_IN_PERIOD + " group by s.activity_topic_id", period(pillarId, enrollmentIds, from, to),
                (result, row) -> new TopicDeliveryRow(result.getInt("activity_topic_id"), result.getLong("sessions"),
                        result.getObject("last_delivered", LocalDate.class)));
    }

    public List<OtherTopicDeliveryRow> findOtherTopicDeliveries(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        return jdbc.query("""
                select s.activity_type_id, s.content_summary, count(*) sessions, max(s.session_date) last_delivered
                from activity_session s
                where s.activity_type_id is not null and s.activity_topic_id is null and
                """ + LIVE_SESSIONS_IN_PERIOD + " group by s.activity_type_id, s.content_summary order by s.content_summary",
                period(pillarId, enrollmentIds, from, to),
                (result, row) -> new OtherTopicDeliveryRow(result.getInt("activity_type_id"), result.getString("content_summary"),
                        result.getLong("sessions"), result.getObject("last_delivered", LocalDate.class)));
    }

    public List<TrainingDeliveryRow> findTrainingDeliveries(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        return jdbc.query("""
                select s.training_module_code, s.training_topic_code, count(*) sessions, max(s.session_date) last_delivered
                from activity_session s
                where s.training_module_code is not null and
                """ + LIVE_SESSIONS_IN_PERIOD + " group by s.training_module_code, s.training_topic_code",
                period(pillarId, enrollmentIds, from, to),
                (result, row) -> new TrainingDeliveryRow(result.getString("training_module_code"), result.getString("training_topic_code"),
                        result.getLong("sessions"), result.getObject("last_delivered", LocalDate.class)));
    }

    /** Each participant who attended the pillar's live sessions, with the distinct {@code plannedTopicIds} attended. */
    public List<ParticipantAttendanceRow> findParticipantAttendance(final int pillarId, final Collection<Integer> enrollmentIds,
                                                                    final Collection<Integer> plannedTopicIds) {
        return jdbc.query("""
                select coalesce(a.participant_id, m.participant_id) participant_id,
                       count(distinct case when s.activity_topic_id in (:topicIds) then s.activity_topic_id end) planned_topics,
                       max(s.session_date) last_attended
                from activity_attendance a
                join activity_session s on s.id = a.session_id
                left join programme_group_member m on m.id = a.group_member_id
                where a.is_deleted = false and coalesce(a.participant_id, m.participant_id) is not null and
                """ + LIVE_SESSIONS_IN_PERIOD + " group by coalesce(a.participant_id, m.participant_id)",
                period(pillarId, enrollmentIds, null, null).addValue("topicIds", orNoRow(plannedTopicIds)),
                (result, row) -> new ParticipantAttendanceRow(result.getInt("participant_id"), result.getLong("planned_topics"),
                        result.getObject("last_attended", LocalDate.class)));
    }

    private static MapSqlParameterSource period(final int pillarId, final Collection<Integer> enrollmentIds, final LocalDate from, final LocalDate to) {
        return new MapSqlParameterSource("pillarId", pillarId)
                .addValue("enrollmentIds", orNoRow(enrollmentIds))
                .addValue("from", from, Types.DATE)
                .addValue("to", to, Types.DATE);
    }

    private static Collection<Integer> orNoRow(final Collection<Integer> ids) {
        return ids.isEmpty() ? List.of(NO_ROW) : ids;
    }

    /** The activity type of each session that has one (WEE training sessions have none). */
    public Map<Integer, SessionActivityTypeDto> findActivityTypes(final Collection<Integer> sessionIds) {
        Map<Integer, SessionActivityTypeDto> types = new HashMap<>();
        jdbc.query("""
                select s.id, t.id as type_id, t.name as type_name
                from activity_session s join activity_type t on t.id = s.activity_type_id
                where s.id in (:ids)
                """, new MapSqlParameterSource("ids", orNoRow(sessionIds)),
                result -> {
                    types.put(result.getInt("id"), new SessionActivityTypeDto(result.getInt("type_id"), result.getString("type_name")));
                });
        return types;
    }
}
