package com.egroup.creawmerl.platform.participants.repository;

import com.egroup.creawmerl.platform.participants.dto.OrganisationFiltersDto;
import com.egroup.creawmerl.platform.participants.model.Organisation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Organisation rows. */
public interface OrganisationRepository extends JpaRepository<Organisation, Integer> {

    /**
     * Live organisations by optional status, a search on the name, and the wards of the location filter
     * ({@code null} for anywhere; an empty collection matches nothing).
     */
    @Query("""
            select o from Organisation o
            where o.deleted = false
              and (:#{#filters.status} is null or o.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(o.name) like :#{#filters.searchPattern()})
              and (:anyWard = true or o.wardId in :wardIds)
            """)
    Page<Organisation> findWithFilters(@Param("filters") OrganisationFiltersDto filters, @Param("anyWard") boolean anyWard,
                                       @Param("wardIds") Collection<Integer> wardIds, Pageable pageable);

    /** Ids of live organisations whose name contains {@code pattern} (lower case, with {@code %}). */
    @Query("select o.id from Organisation o where o.deleted = false and lower(o.name) like :pattern")
    Set<Integer> findIdsMatching(@Param("pattern") String pattern);

    /** The distinct wards of these live organisations. */
    @Query("select distinct o.wardId from Organisation o where o.id in :ids and o.deleted = false and o.wardId is not null")
    Set<Integer> findWardIdsByIdIn(@Param("ids") Collection<Integer> ids);

    List<Organisation> findByIdInAndDeletedFalse(Collection<Integer> ids);

    List<Organisation> findByDeletedFalseAndStatusOrderById(String status);
}
