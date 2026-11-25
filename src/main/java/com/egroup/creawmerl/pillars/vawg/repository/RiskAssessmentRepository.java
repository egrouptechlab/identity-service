package com.egroup.creawmerl.pillars.vawg.repository;

import com.egroup.creawmerl.pillars.vawg.model.RiskAssessment;
import com.egroup.creawmerl.pillars.vawg.model.RiskLevel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Data access for {@code RiskAssessment}. */
public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment, Integer> {

    /** The assessment a replayed app record already made. */
    Optional<RiskAssessment> findByClientId(String clientId);

    /** One enrolment's assessments that aren't deleted. */
    Page<RiskAssessment> findByEnrollmentIdAndDeletedFalse(int enrollmentId, Pageable pageable);

    /** Each of these enrolments' latest assessment (newest date, then highest id); an enrolment with none is absent. */
    @Query("""
            select r from RiskAssessment r
            where r.enrollmentId in :enrollmentIds and r.deleted = false
              and not exists (select 1 from RiskAssessment later
                               where later.enrollmentId = r.enrollmentId and later.deleted = false
                                 and (later.assessmentDate > r.assessmentDate
                                      or (later.assessmentDate = r.assessmentDate and later.id > r.id)))
            """)
    List<RiskAssessment> findLatestByEnrollmentIdIn(@Param("enrollmentIds") Collection<Integer> enrollmentIds);

    /** Ids of enrolments whose latest assessment's level is one of {@code levels}. */
    @Query("""
            select r.enrollmentId from RiskAssessment r
            where r.deleted = false and r.riskLevel in :levels
              and not exists (select 1 from RiskAssessment later
                               where later.enrollmentId = r.enrollmentId and later.deleted = false
                                 and (later.assessmentDate > r.assessmentDate
                                      or (later.assessmentDate = r.assessmentDate and later.id > r.id)))
            """)
    Set<Integer> findEnrollmentIdsWithLatestRiskLevelIn(@Param("levels") Collection<RiskLevel> levels);
}
