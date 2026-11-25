package com.egroup.creawmerl.pillars.vawg.repository;

import com.egroup.creawmerl.pillars.vawg.model.EnrollmentServicePath;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Data access for {@code EnrollmentServicePath}. */
public interface EnrollmentServicePathRepository extends JpaRepository<EnrollmentServicePath, Integer> {

    /** The enrolment's row for the path, open or closed; the unique key allows one. */
    Optional<EnrollmentServicePath> findByEnrollmentIdAndPathCodeAndDeletedFalse(int enrollmentId, ServicePath pathCode);

    /** The enrolment's open paths, in the order they were added. */
    List<EnrollmentServicePath> findByEnrollmentIdAndClosedAtIsNullAndDeletedFalseOrderByIdAsc(int enrollmentId);
}
