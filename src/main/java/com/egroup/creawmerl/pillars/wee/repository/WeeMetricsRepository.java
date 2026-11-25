package com.egroup.creawmerl.pillars.wee.repository;

import com.egroup.creawmerl.pillars.wee.dto.TraineeMetricsDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/** Aggregate counts of WEE records. A live placement isn't deleted and is {@code ACTIVE}. */
@Repository
@RequiredArgsConstructor
public class WeeMetricsRepository {

    /** Matches no row: {@code in ()} isn't valid SQL. */
    private static final int NO_ENROLLMENT = 0;

    private final NamedParameterJdbcTemplate jdbc;

    /** Callers pass at least one enrolment id. */
    public TraineeMetricsDto countTrainees(final Collection<Integer> enrollmentIds) {
        return jdbc.queryForObject("""
                select count(*) enrolled,
                       coalesce(sum(training_status = 'completed'), 0) completed,
                       coalesce(sum(training_status = 'dropped_out'), 0) dropped_out,
                       coalesce(sum(training_status = 'completed'
                                    and current_work_status in ('employed', 'self_employed')), 0) in_work,
                       count(distinct case when training_status = 'ongoing' then enrollment_id end) in_training
                from skilling_training_enrollments
                where is_deleted = false and status = 'ACTIVE' and enrollment_id in (:ids)
                """, new MapSqlParameterSource("ids", enrollmentIds),
                (result, row) -> TraineeMetricsDto.builder()
                        .enrolled(result.getLong("enrolled"))
                        .completed(result.getLong("completed"))
                        .droppedOut(result.getLong("dropped_out"))
                        .inWork(result.getLong("in_work"))
                        .inTraining(result.getLong("in_training"))
                        .build());
    }

    /** Of these enrolments, at least one, those with a {@code GRADUATED} graduation. */
    public long countGraduated(final Collection<Integer> enrollmentIds) {
        Long count = jdbc.queryForObject("""
                select count(distinct enrollment_id) from wee_graduations
                where is_deleted = false and graduation_status = 'GRADUATED' and enrollment_id in (:ids)
                """, new MapSqlParameterSource("ids", enrollmentIds), Long.class);
        return count == null ? 0 : count;
    }

    /** Grant applications not yet approved or declined, with no enrolment or one of these. */
    public long countGrantsPending(final Collection<Integer> enrollmentIds) {
        Long count = jdbc.queryForObject("""
                select count(*) from wee_grants
                where is_deleted = false and status in ('ACTIVE', 'PREPARED', 'REVIEWED')
                  and (enrollment_id is null or enrollment_id in (:ids))
                """, new MapSqlParameterSource("ids", enrollmentIds.isEmpty() ? List.of(NO_ENROLLMENT) : enrollmentIds), Long.class);
        return count == null ? 0 : count;
    }
}
