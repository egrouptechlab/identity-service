package com.egroup.creawmerl.platform.usermanagement.repository;

import com.egroup.creawmerl.platform.usermanagement.dto.UserServiceAssignmentFiltersDto;
import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import com.egroup.creawmerl.platform.usermanagement.model.UserServiceAssignment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface UserServiceAssignmentRepository extends JpaRepository<UserServiceAssignment, Integer> {

    Optional<UserServiceAssignment> findByUserIdAndPillarIdAndServiceCode(Integer userId, Integer pillarId, StaffServiceCode serviceCode);

    @Query("""
            select a from UserServiceAssignment a where a.deleted = false
              and (:#{#filters.userId} is null or a.userId = :#{#filters.userId})
              and (:#{#filters.pillarId} is null or a.pillarId = :#{#filters.pillarId})
              and (:#{#filters.serviceCode} is null or a.serviceCode = :#{#filters.serviceCode})
              and (:#{#filters.status} is null or a.status = :#{#filters.status})
            """)
    Page<UserServiceAssignment> findWithFilters(@Param("filters") UserServiceAssignmentFiltersDto filters, Pageable pageable);
}
