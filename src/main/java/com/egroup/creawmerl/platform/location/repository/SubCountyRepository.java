package com.egroup.creawmerl.platform.location.repository;

import com.egroup.creawmerl.platform.location.model.SubCounty;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Queries over {@code sub_county}. */
public interface SubCountyRepository extends JpaRepository<SubCounty, Integer> {

    /** Rows by optional status, county and name search; deleted ones only when asked for. */
    @Query("""
            select x from SubCounty x
            where     (:#{#filters.includeDeleted} = true or x.deleted = false)
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(x.name) like :#{#filters.searchPattern()})
              and (:#{#filters.countyId} is null or x.countyId = :#{#filters.countyId})
            """)
    Page<SubCounty> findWithFilters(@Param("filters") LookupFiltersDto filters, Pageable pageable);

    /** For the unique-name check: sub-county names are unique within their county. */
    Optional<SubCounty> findByCountyIdAndNameIgnoreCase(Integer countyId, String name);

    /** Whether a county still has a sub-county that is active: it can't be retired before them. */
    boolean existsByCountyIdAndStatusAndDeletedFalse(Integer countyId, String status);

    /** Every row that isn't deleted, retired ones included, for the shared reference data. */
    List<SubCounty> findByDeletedFalseOrderByName();
}
