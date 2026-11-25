package com.egroup.creawmerl.platform.programmes.repository;

import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Queries over {@code activity_type}. */
public interface ActivityTypeRepository extends JpaRepository<ActivityType, Integer> {

    /** Rows by optional status, pillar and name search; deleted ones only when asked for. */
    @Query("""
            select x from ActivityType x
            where     (:#{#filters.includeDeleted} = true or x.deleted = false)
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(x.name) like :#{#filters.searchPattern()})
              and (:#{#filters.pillarId} is null or x.pillarId = :#{#filters.pillarId})
            """)
    Page<ActivityType> findWithFilters(@Param("filters") LookupFiltersDto filters, Pageable pageable);

    /** For the unique-name check: activity type names are unique within their pillar. */
    Optional<ActivityType> findByPillarIdAndNameIgnoreCase(Integer pillarId, String name);

    /** For code generation: codes are unique within the pillar. */
    boolean existsByPillarIdAndCode(Integer pillarId, String code);
    Optional<ActivityType> findByPillarIdAndCode(Integer pillarId, String code);

    /** Every row that isn't deleted, retired ones included, for the shared reference data. */
    List<ActivityType> findByDeletedFalseOrderByName();

    List<ActivityType> findByPillarIdAndStatusAndDeletedFalseOrderByNameAscIdAsc(Integer pillarId, String status);
}
