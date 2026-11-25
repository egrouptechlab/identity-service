package com.egroup.creawmerl.platform.location.repository;

import com.egroup.creawmerl.platform.location.model.Ward;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Queries over {@code ward}. */
public interface WardRepository extends JpaRepository<Ward, Integer> {

    /** Rows by optional status, sub-county and name search; deleted ones only when asked for. */
    @Query("""
            select x from Ward x
            where     (:#{#filters.includeDeleted} = true or x.deleted = false)
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(x.name) like :#{#filters.searchPattern()})
              and (:#{#filters.subCountyId} is null or x.subCountyId = :#{#filters.subCountyId})
            """)
    Page<Ward> findWithFilters(@Param("filters") LookupFiltersDto filters, Pageable pageable);

    /** For the unique-name check: ward names are unique within their sub-county. */
    Optional<Ward> findBySubCountyIdAndNameIgnoreCase(Integer subCountyId, String name);

    /** Whether a sub-county still has a ward that is active: it can't be retired before them. */
    boolean existsBySubCountyIdAndStatusAndDeletedFalse(Integer subCountyId, String status);

    /** Every row that isn't deleted, retired ones included, for the shared reference data. */
    List<Ward> findByDeletedFalseOrderByName();
}
