package com.egroup.creawmerl.reporting.repository;

import jakarta.persistence.Tuple;
import com.egroup.creawmerl.reporting.model.NarrativeReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface NarrativeReportRepository extends JpaRepository<NarrativeReport, Integer> {

    Optional<NarrativeReport> findByIdAndDeletedFalse(Integer id);

    List<NarrativeReport> findByProjectIdAndDeletedFalseOrderByReportingPeriodEndAscIdAsc(Integer projectId);

    List<NarrativeReport> findByProjectIdInAndDeletedFalseAndStatus(List<Integer> projectIds, String status);

    @Query("""
            select report.projectId as projectId, count(report) as reportCount
            from NarrativeReport report
            where report.deleted = false and report.status = :#{T(com.egroup.creawmerl.shared.model.RecordStatus).ACTIVE.name()}
              and report.submittedDate is null
              and report.reportingPeriodEnd < :asOf
              and report.projectId in :projectIds
            group by report.projectId
            """)
    List<Tuple> findOverdueCounts(@Param("projectIds") List<Integer> projectIds,
                                                      @Param("asOf") LocalDate asOf);
}
