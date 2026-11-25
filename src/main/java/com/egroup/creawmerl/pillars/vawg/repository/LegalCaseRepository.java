package com.egroup.creawmerl.pillars.vawg.repository;

import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Data access for {@code LegalCase}. */
public interface LegalCaseRepository extends JpaRepository<LegalCase, Integer> {

    /** The case a replayed app record already opened. */
    Optional<LegalCase> findByClientId(String clientId);

    @Query("""
            select c from LegalCase c
            where c.deleted = false
              and (:enrollmentId is null or c.enrollmentId = :enrollmentId)
            """)
    Page<LegalCase> findWithFilters(@Param("enrollmentId") Integer enrollmentId, Pageable pageable);

    /** The live rows of these enrolments. */
    List<LegalCase> findByEnrollmentIdInAndDeletedFalse(Collection<Integer> enrollmentIds);
}
