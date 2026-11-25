package com.egroup.creawmerl.pillars.wee.repository;

import com.egroup.creawmerl.pillars.wee.dto.GraduationFiltersDto;
import com.egroup.creawmerl.pillars.wee.model.WeeGraduation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WeeGraduationRepository extends JpaRepository<WeeGraduation, Integer> {

    Optional<WeeGraduation> findByIdAndDeletedFalse(Integer id);

    /** The enrolment's graduation, deleted or not: the unique key allows one per enrolment. */
    Optional<WeeGraduation> findByEnrollmentId(Integer enrollmentId);

    /** Graduations by optional status, in id order. */
    @Query("""
            select graduation from WeeGraduation graduation
            where graduation.deleted = false
              and (:#{#filters.graduationStatus} is null or graduation.graduationStatus = :#{#filters.graduationStatus})
            """)
    Page<WeeGraduation> findWithFilters(@Param("filters") GraduationFiltersDto filters, Pageable pageable);
}
