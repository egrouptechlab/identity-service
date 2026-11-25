package com.egroup.creawmerl.pillars.wee.repository;

import com.egroup.creawmerl.pillars.wee.model.WeeBdsVisit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WeeBdsVisitRepository extends JpaRepository<WeeBdsVisit, Integer> {

    Optional<WeeBdsVisit> findByClientId(String clientId);

    /** The enrolment's highest visit number, removed visits included; 0 before the first. */
    @Query("select coalesce(max(visit.visitNo), 0) from WeeBdsVisit visit where visit.enrollmentId = :enrollmentId")
    int findLastVisitNo(@Param("enrollmentId") int enrollmentId);

    /** One enrolment's visits that aren't deleted. */
    Page<WeeBdsVisit> findByEnrollmentIdAndDeletedFalse(int enrollmentId, Pageable pageable);
}
