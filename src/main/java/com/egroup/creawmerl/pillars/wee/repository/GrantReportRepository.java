package com.egroup.creawmerl.pillars.wee.repository;

import jakarta.persistence.Tuple;
import com.egroup.creawmerl.pillars.wee.model.GrantReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GrantReportRepository extends JpaRepository<GrantReport, Integer> {

    Optional<GrantReport> findByIdAndDeletedFalse(Integer id);

    List<GrantReport> findByGrantAwardIdAndDeletedFalseOrderByDueDateAscIdAsc(Integer grantAwardId);

    boolean existsByGrantAwardIdAndDeletedFalseAndSubmittedDateNotNull(Integer grantAwardId);

    @Query("""
            select report.id as id, award.id as grantAwardId,
                application.id as applicationId, application.projectId as projectId,
                report.reportingPeriodStart as reportingPeriodStart,
                report.reportingPeriodEnd as reportingPeriodEnd, report.dueDate as dueDate,
                report.submittedDate as submittedDate, report.documentId as documentId, report.notes as notes
            from GrantReport report, WeeGrantAward award, WeeGrantApplication application
            where report.id = :reportId and report.deleted = false and report.status = :#{T(com.egroup.creawmerl.shared.model.RecordStatus).ACTIVE.name()}
              and award.deleted = false and application.deleted = false
              and award.id = report.grantAwardId
              and application.id = award.applicationId
            """)
    Optional<Tuple> findCalendarSnapshotById(@Param("reportId") Integer reportId);

    @Query("""
            select report.id as id, award.id as grantAwardId,
                application.id as applicationId, application.projectId as projectId,
                report.reportingPeriodStart as reportingPeriodStart,
                report.reportingPeriodEnd as reportingPeriodEnd, report.dueDate as dueDate,
                report.submittedDate as submittedDate, report.documentId as documentId, report.notes as notes
            from GrantReport report, WeeGrantAward award, WeeGrantApplication application
            where report.deleted = false and report.status = :#{T(com.egroup.creawmerl.shared.model.RecordStatus).ACTIVE.name()}
              and award.deleted = false and application.deleted = false
              and award.id = report.grantAwardId
              and application.id = award.applicationId
            order by report.dueDate, report.id
            """)
    List<Tuple> findCalendarSnapshots();

    @Query("""
            select report.id as id, award.id as grantAwardId,
                application.id as applicationId, application.projectId as projectId,
                report.reportingPeriodStart as reportingPeriodStart,
                report.reportingPeriodEnd as reportingPeriodEnd, report.dueDate as dueDate,
                report.submittedDate as submittedDate, report.documentId as documentId, report.notes as notes
            from GrantReport report, WeeGrantAward award, WeeGrantApplication application
            where report.deleted = false and report.status = :#{T(com.egroup.creawmerl.shared.model.RecordStatus).ACTIVE.name()}
              and award.deleted = false and application.deleted = false
              and award.id = report.grantAwardId
              and application.id = award.applicationId
              and application.projectId in :projectIds
            order by report.dueDate, report.id
            """)
    List<Tuple> findCalendarSnapshotsForProjects(@Param("projectIds") List<Integer> projectIds);
}
