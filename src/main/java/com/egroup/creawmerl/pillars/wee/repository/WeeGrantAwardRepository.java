package com.egroup.creawmerl.pillars.wee.repository;

import jakarta.persistence.Tuple;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantAward;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WeeGrantAwardRepository extends JpaRepository<WeeGrantAward, Integer> {

    Optional<WeeGrantAward> findByIdAndDeletedFalse(Integer id);

    Optional<WeeGrantAward> findByApplicationIdAndDeletedFalse(Integer applicationId);

    List<WeeGrantAward> findByApplicationIdInAndDeletedFalse(Collection<Integer> applicationIds);

    /** The award of the enrolment's approved application, when there is one. */
    @Query("""
            select award.id from WeeGrantAward award, WeeGrantApplication application
            where award.applicationId = application.id and award.deleted = false and application.deleted = false
              and application.enrollmentId = :enrollmentId
              and application.status = :#{T(com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus).APPROVED.name()}
            """)
    Optional<Integer> findAwardIdOfEnrollment(@Param("enrollmentId") int enrollmentId);

    /** The award of an application, deleted or not: the unique key allows one per application. */
    Optional<WeeGrantAward> findByApplicationId(Integer applicationId);

    @Query("""
            select award.id as id, application.id as applicationId, application.projectId as projectId
            from WeeGrantAward award, WeeGrantApplication application
            where award.deleted = false and award.status = :#{T(com.egroup.creawmerl.shared.model.RecordStatus).ACTIVE.name()}
              and application.deleted = false and application.status = :#{T(com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus).APPROVED.name()}
              and application.id = award.applicationId
              and application.projectId in :projectIds
            order by award.id
            """)
    List<Tuple> findReportableAwards(@Param("projectIds") List<Integer> projectIds);
}
