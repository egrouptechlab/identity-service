package com.egroup.creawmerl.platform.usermanagement.repository;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Queries on the {@code role} table. */
public interface RoleRepository extends JpaRepository<Role, Integer> {

    /** Counts retired roles too: they keep their code reserved. */
    boolean existsByCodeIgnoreCase(String code);

    /** Roles that aren't deleted, by optional status and a search on code and name. */
    @Query("""
            select r from Role r
            where r.deleted = false
              and (:#{#filters.status} is null or r.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null
                   or lower(r.code) like :#{#filters.searchPattern()}
                   or lower(r.name) like :#{#filters.searchPattern()})
            """)
    Page<Role> findWithFilters(@Param("filters") FiltersDto filters, Pageable pageable);

    List<Role> findByDeletedFalseOrderByName();
}
