package com.egroup.creawmerl.pillars.wee.repository;

import com.egroup.creawmerl.pillars.wee.dto.ProjectGrantMetricsDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ProjectGrantMetricsRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public List<ProjectGrantMetricsDto> findForProjects(final List<Integer> projectIds, final LocalDate asOf) {
        return jdbc.query("""
                select projects.project_id,
                       (select count(*) from wee_grants application
                        where application.project_id = projects.project_id and application.is_deleted = false) applications_count,
                       (select count(*) from wee_grant_awards award
                        join wee_grants application on application.id = award.application_id
                        where application.project_id = projects.project_id and award.is_deleted = false
                          and application.is_deleted = false) awards_count,
                       (select coalesce(sum(award.amount_awarded), 0) from wee_grant_awards award
                        join wee_grants application on application.id = award.application_id
                        where application.project_id = projects.project_id and award.is_deleted = false
                          and application.is_deleted = false) awarded_total,
                       (select coalesce(sum(disbursement.amount), 0) from wee_grant_disbursements disbursement
                        join wee_grant_awards award on award.id = disbursement.grant_id
                        join wee_grants application on application.id = award.application_id
                        where application.project_id = projects.project_id and disbursement.is_deleted = false
                          and award.is_deleted = false and application.is_deleted = false) disbursed_total,
                       (select count(*) from wee_grant_reports report
                        join wee_grant_awards award on award.id = report.grant_award_id
                        join wee_grants application on application.id = award.application_id
                        where application.project_id = projects.project_id and report.is_deleted = false
                          and award.is_deleted = false and application.is_deleted = false
                          and report.submitted_date is null and report.due_date < :asOf) overdue_reports_count
                from (select distinct project_id from wee_grants
                      where is_deleted = false and project_id in (:projectIds)) projects
                """, new MapSqlParameterSource()
                .addValue("projectIds", projectIds)
                .addValue("asOf", asOf),
                (result, row) -> ProjectGrantMetricsDto.builder()
                        .projectId(result.getInt("project_id"))
                        .applicationsCount(result.getLong("applications_count"))
                        .awardsCount(result.getLong("awards_count"))
                        .awardedTotal(result.getBigDecimal("awarded_total"))
                        .disbursedTotal(result.getBigDecimal("disbursed_total"))
                        .overdueReportsCount(result.getLong("overdue_reports_count"))
                        .build());
    }
}
