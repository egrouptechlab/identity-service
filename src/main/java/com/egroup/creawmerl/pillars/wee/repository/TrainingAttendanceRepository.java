package com.egroup.creawmerl.pillars.wee.repository;

import com.egroup.creawmerl.pillars.wee.model.TrainingAttendance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Data access for weekly WEE training attendance. */
public interface TrainingAttendanceRepository extends JpaRepository<TrainingAttendance, Integer> {

    Optional<TrainingAttendance> findByClientId(String clientId);

    Optional<TrainingAttendance> findByTrainingEnrollmentIdAndWeekNo(int trainingEnrollmentId, int weekNo);

    List<TrainingAttendance> findByTrainingEnrollmentIdOrderByWeekNoAscIdAsc(int trainingEnrollmentId);

    /** The attendance of one enrolment's placements, leaving out deleted rows and deleted placements. */
    @Query("""
            select a from TrainingAttendance a
            where a.deleted = false
              and a.trainingEnrollmentId in (select t.id from TrainingEnrollment t where t.enrollmentId = :enrollmentId and t.deleted = false)
            """)
    Page<TrainingAttendance> findByEnrollmentId(@Param("enrollmentId") int enrollmentId, Pageable pageable);
}
