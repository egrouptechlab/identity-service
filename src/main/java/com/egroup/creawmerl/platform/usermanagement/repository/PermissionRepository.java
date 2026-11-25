package com.egroup.creawmerl.platform.usermanagement.repository;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.platform.usermanagement.model.Permission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Queries on the {@code permission} table. */
public interface PermissionRepository extends JpaRepository<Permission, Integer> {

    /** Counts retired permissions too: they keep their code reserved. */
    boolean existsByCodeIgnoreCase(String code);

    /** Permissions that aren't deleted, by optional status and a search on code, module and name. */
    @Query("""
            select p from Permission p
            where p.deleted = false
              and (:#{#filters.status} is null or p.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null
                   or lower(p.code) like :#{#filters.searchPattern()}
                   or lower(p.module) like :#{#filters.searchPattern()}
                   or lower(p.name) like :#{#filters.searchPattern()})
            """)
    Page<Permission> findWithFilters(@Param("filters") FiltersDto filters, Pageable pageable);
}
