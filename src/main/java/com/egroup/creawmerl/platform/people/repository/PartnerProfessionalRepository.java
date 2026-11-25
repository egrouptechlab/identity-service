package com.egroup.creawmerl.platform.people.repository;

import com.egroup.creawmerl.platform.people.dto.PartnerProfessionalFiltersDto;
import com.egroup.creawmerl.platform.people.model.PartnerProfessional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Data access for {@code PartnerProfessional}. */
public interface PartnerProfessionalRepository extends JpaRepository<PartnerProfessional, Integer> {

    /** Professionals that aren't deleted, by optional status, type and a search on their names. */
    @Query("""
            select x from PartnerProfessional x
            where x.deleted = false
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.professionType} is null or x.professionType = :#{#filters.professionType})
              and (:#{#filters.searchPattern()} is null
                   or lower(x.firstName) like :#{#filters.searchPattern()}
                   or lower(x.middleName) like :#{#filters.searchPattern()}
                   or lower(x.lastName) like :#{#filters.searchPattern()})
            """)
    Page<PartnerProfessional> findWithFilters(@Param("filters") PartnerProfessionalFiltersDto filters, Pageable pageable);

    /** Active professionals, by an optional {@code LIKE} pattern on their names: the professionals a form may name. */
    @Query("""
            select x from PartnerProfessional x
            where x.deleted = false and x.status = 'ACTIVE'
              and (:pattern is null or lower(x.firstName) like :pattern or lower(x.middleName) like :pattern
                   or lower(x.lastName) like :pattern)
            """)
    List<PartnerProfessional> findActiveByName(@Param("pattern") String pattern);
}
