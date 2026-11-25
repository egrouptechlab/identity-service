package com.egroup.creawmerl.platform.programmes.repository;

import com.egroup.creawmerl.platform.programmes.dto.GroupFiltersDto;
import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroup;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface ProgrammeGroupRepository extends JpaRepository<ProgrammeGroup, Integer> {
    Optional<ProgrammeGroup> findByClientId(String clientId);
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ProgrammeGroup x set x.groupCode = :code where x.id = :id")
    void assignGroupCode(@Param("id") int id, @Param("code") String code);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from ProgrammeGroup x where x.id = :id and x.deleted = false")
    Optional<ProgrammeGroup> findLockedById(@Param("id") int id);
    @Query("""
            select x from ProgrammeGroup x where x.deleted = false and x.pillarId = :pillar
            and (:#{#filters.approvalStatus} is null or x.approvalStatus = :#{#filters.approvalStatus})
            and (:#{#filters.searchPattern()} is null or lower(x.name) like :#{#filters.searchPattern()})
            """)
    Page<ProgrammeGroup> findWithFilters(@Param("pillar") int pillar, @Param("filters") GroupFiltersDto filters, Pageable pageable);
}
