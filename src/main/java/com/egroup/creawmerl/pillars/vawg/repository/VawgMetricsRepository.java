package com.egroup.creawmerl.pillars.vawg.repository;

import com.egroup.creawmerl.pillars.vawg.dto.VawgCaseMetricsDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;

/** Aggregate counts of VAWG records under given enrolments; callers pass at least one enrolment id. */
@Repository
@RequiredArgsConstructor
public class VawgMetricsRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public VawgCaseMetricsDto countCases(final Collection<Integer> enrollmentIds, final LocalDate quarterStart, final LocalDate quarterEnd) {
        return jdbc.queryForObject("""
                select (select count(*) from vawg_legal_cases
                        where is_deleted = false and enrollment_id in (:ids) and closed_date is null) open_cases,
                       (select count(*) from vawg_legal_cases
                        where is_deleted = false and enrollment_id in (:ids) and closed_date is not null) concluded,
                       (select count(*) from vawg_counselling_sessions
                        where is_deleted = false and enrollment_id in (:ids)) counselling_sessions,
                       (select count(*) from vawg_counselling_sessions
                        where is_deleted = false and enrollment_id in (:ids)
                          and session_date between :quarterStart and :quarterEnd) counselling_this_quarter,
                       (select count(*) from vawg_mediation_cases
                        where is_deleted = false and enrollment_id in (:ids) and outcome is null) open_mediations,
                       (select count(*) from vawg_mediation_cases
                        where is_deleted = false and enrollment_id in (:ids) and outcome = 'RESOLVED'
                          and closed_date between :quarterStart and :quarterEnd) mediations_resolved_this_quarter
                """, new MapSqlParameterSource()
                        .addValue("ids", enrollmentIds)
                        .addValue("quarterStart", quarterStart)
                        .addValue("quarterEnd", quarterEnd),
                (result, row) -> VawgCaseMetricsDto.builder()
                        .openCases(result.getLong("open_cases"))
                        .concluded(result.getLong("concluded"))
                        .counsellingSessions(result.getLong("counselling_sessions"))
                        .counsellingThisQuarter(result.getLong("counselling_this_quarter"))
                        .openMediations(result.getLong("open_mediations"))
                        .mediationsResolvedThisQuarter(result.getLong("mediations_resolved_this_quarter"))
                        .build());
    }

    /** Enrolments whose latest risk assessment (newest date, then highest id) is {@code HIGH} or {@code SEVERE}. */
    public long countHighRisk(final Collection<Integer> enrollmentIds) {
        Long count = jdbc.queryForObject("""
                select count(*) from vawg_risk_assessments assessment
                where assessment.is_deleted = false and assessment.enrollment_id in (:ids)
                  and assessment.risk_level in ('HIGH', 'SEVERE')
                  and not exists (select 1 from vawg_risk_assessments later
                                  where later.enrollment_id = assessment.enrollment_id and later.is_deleted = false
                                    and (later.assessment_date > assessment.assessment_date
                                         or (later.assessment_date = assessment.assessment_date and later.id > assessment.id)))
                """, new MapSqlParameterSource("ids", enrollmentIds), Long.class);
        return count == null ? 0 : count;
    }
}
