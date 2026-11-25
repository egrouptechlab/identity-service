package com.egroup.creawmerl.platform.projects.repository;

import com.egroup.creawmerl.platform.projects.model.Donor;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Data access for {@code Donor}. */
public interface DonorRepository extends JpaRepository<Donor, Integer> {

    /** Rows by optional status and name search; deleted ones only when asked for. */
    @Query("""
            select x from Donor x
            where     (:#{#filters.includeDeleted} = true or x.deleted = false)
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(x.name) like :#{#filters.searchPattern()})
            """)
    Page<Donor> findWithFilters(@Param("filters") LookupFiltersDto filters, Pageable pageable);

    Optional<Donor> findByNameIgnoreCase(String name);

    /** Every row that isn't deleted, retired ones included, for the shared reference data. */
    List<Donor> findByDeletedFalseOrderByName();
}
