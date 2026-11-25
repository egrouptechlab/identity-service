package com.egroup.creawmerl.pillars.wee.repository;

import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentFiltersDto;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Data access for WEE skills-training placements. */
public interface TrainingEnrollmentRepository extends JpaRepository<TrainingEnrollment, Integer> {

    Optional<TrainingEnrollment> findByClientId(String clientId);

    Optional<TrainingEnrollment> findByIdAndDeletedFalse(int id);

    boolean existsByEnrollmentIdAndDeletedFalseAndStatus(int enrollmentId, String status);

    @Query("""
            select x from TrainingEnrollment x
            where x.deleted = false and x.enrollmentId in :enrollmentIds
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.enrollmentId} is null or x.enrollmentId = :#{#filters.enrollmentId})
              and (:#{#filters.trainingStatus} is null or x.trainingStatus = :#{#filters.trainingStatus})
              and (:#{#filters.searchPattern()} is null or lower(x.courseName) like :#{#filters.searchPattern()}
                   or lower(x.institutionName) like :#{#filters.searchPattern()})
            """)
    Page<TrainingEnrollment> findWithFilters(@Param("filters") TrainingEnrollmentFiltersDto filters,
                                             @Param("enrollmentIds") List<Integer> enrollmentIds,
                                             Pageable pageable);

    List<TrainingEnrollment> findByEnrollmentIdAndDeletedFalseOrderByIdDesc(int enrollmentId);

    /** One enrolment's placements that aren't deleted. */
    Page<TrainingEnrollment> findByEnrollmentIdAndDeletedFalse(int enrollmentId, Pageable pageable);
}
