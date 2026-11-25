package com.egroup.creawmerl.pillars.wros.repository;

import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessment;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface OrganisationAssessmentRepository extends JpaRepository<OrganisationAssessment, Integer> {

    Optional<OrganisationAssessment> findByIdAndDeletedFalse(int id);

    @Query("""
            select a from OrganisationAssessment a
            where a.deleted = false
              and (:#{#filters.status} is null or a.status = :#{#filters.status})
              and (:anyOrganisation = true or a.organisationId in :organisationIds)
            """)
    Page<OrganisationAssessment> findWithFilters(@Param("filters") FiltersDto filters,
                                                @Param("anyOrganisation") boolean anyOrganisation,
                                                @Param("organisationIds") Collection<Integer> organisationIds,
                                                Pageable pageable);
}
