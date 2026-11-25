package com.egroup.creawmerl.pillars.wee.repository;

import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationFiltersDto;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WeeGrantApplicationRepository extends JpaRepository<WeeGrantApplication, Integer> {

    Optional<WeeGrantApplication> findByIdAndDeletedFalse(Integer id);

    Optional<WeeGrantApplication> findByClientId(String clientId);

    boolean existsByProjectIdAndDeletedFalse(Integer projectId);

    /** Whether the enrolment already has an application that isn't declined: one per enrolment. */
    boolean existsByEnrollmentIdAndDeletedFalseAndStatusNot(Integer enrollmentId, String status);

    /** Applications by optional status and project, in id order. */
    @Query("""
            select application from WeeGrantApplication application
            where application.deleted = false
              and (:#{#filters.status} is null or application.status = :#{#filters.status?.name()})
              and (:#{#filters.projectId} is null or application.projectId = :#{#filters.projectId})
            """)
    Page<WeeGrantApplication> findWithFilters(@Param("filters") GrantApplicationFiltersDto filters, Pageable pageable);

    /** The count per status over the same rows as {@link #findWithFilters} without its status filter. */
    @Query("""
            select application.status, count(application) from WeeGrantApplication application
            where application.deleted = false
              and (:projectId is null or application.projectId = :projectId)
            group by application.status
            """)
    List<Object[]> countByStatus(@Param("projectId") Integer projectId);

    /** One enrolment's applications that aren't deleted. */
    Page<WeeGrantApplication> findByEnrollmentIdAndDeletedFalse(int enrollmentId, Pageable pageable);
}
