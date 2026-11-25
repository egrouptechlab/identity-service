package com.egroup.creawmerl.platform.location.repository;

import com.egroup.creawmerl.platform.location.model.County;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Queries over {@code county}. */
public interface CountyRepository extends JpaRepository<County, Integer> {

    /** Rows by optional status and name search; deleted ones only when asked for. */
    @Query("""
            select x from County x
            where     (:#{#filters.includeDeleted} = true or x.deleted = false)
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(x.name) like :#{#filters.searchPattern()})
            """)
    Page<County> findWithFilters(@Param("filters") LookupFiltersDto filters, Pageable pageable);

    /** For the unique-name check: county names are unique ignoring case. */
    Optional<County> findByNameIgnoreCase(String name);

    /** Every row that isn't deleted, retired ones included, for the shared reference data. */
    List<County> findByDeletedFalseOrderByName();
}
