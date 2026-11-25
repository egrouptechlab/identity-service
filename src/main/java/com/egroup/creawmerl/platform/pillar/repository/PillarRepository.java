package com.egroup.creawmerl.platform.pillar.repository;

import com.egroup.creawmerl.platform.pillar.model.Pillar;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Data access for {@code Pillar}. */
public interface PillarRepository extends JpaRepository<Pillar, Integer> {

    /** Rows by optional status and name search; deleted ones only when asked for. */
    @Query("""
            select x from Pillar x
            where     (:#{#filters.includeDeleted} = true or x.deleted = false)
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(x.name) like :#{#filters.searchPattern()})
            """)
    Page<Pillar> findWithFilters(@Param("filters") LookupFiltersDto filters, Pageable pageable);

    Optional<Pillar> findByCodeIgnoreCase(String code);

    /** Every row that isn't deleted, retired ones included, for the shared reference data. */
    List<Pillar> findByDeletedFalseOrderById();
}
