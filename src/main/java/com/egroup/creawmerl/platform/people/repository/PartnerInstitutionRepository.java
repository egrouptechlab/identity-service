package com.egroup.creawmerl.platform.people.repository;

import com.egroup.creawmerl.platform.people.model.PartnerInstitution;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Data access for {@code PartnerInstitution}. */
public interface PartnerInstitutionRepository extends JpaRepository<PartnerInstitution, Integer> {

    /** Rows by optional status, county and name search; deleted ones only when asked for. */
    @Query("""
            select x from PartnerInstitution x
            where     (:#{#filters.includeDeleted} = true or x.deleted = false)
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(x.name) like :#{#filters.searchPattern()})
              and (:#{#filters.countyId} is null or x.countyId = :#{#filters.countyId})
            """)
    Page<PartnerInstitution> findWithFilters(@Param("filters") LookupFiltersDto filters, Pageable pageable);

    /** Every row that isn't deleted, retired ones included, for the shared reference data. */
    List<PartnerInstitution> findByDeletedFalseOrderByName();

    List<PartnerInstitution> findByNameIgnoreCaseAndDeletedFalseAndStatus(String name, String status);
}
