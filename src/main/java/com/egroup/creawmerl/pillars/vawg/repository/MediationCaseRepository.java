package com.egroup.creawmerl.pillars.vawg.repository;

import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCaseOutcome;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Data access for {@code MediationCase}. An open mediation has no outcome. */
public interface MediationCaseRepository extends JpaRepository<MediationCase, Integer> {

    /** The enrolment's newest open mediation. */
    Optional<MediationCase> findFirstByEnrollmentIdAndOutcomeIsNullAndDeletedFalseOrderByIdDesc(int enrollmentId);

    /** The mediations these legal cases escalated from. */
    List<MediationCase> findByEscalatedToLegalCaseIdInAndDeletedFalse(Collection<Integer> legalCaseIds);

    /** Mediations of one enrolment when {@code enrollmentId} is set; open ones ({@code outcome} {@code null}) or with {@code outcome} unless {@code anyStatus}. */
    @Query("""
            select c from MediationCase c
            where c.deleted = false
              and (:enrollmentId is null or c.enrollmentId = :enrollmentId)
              and (:anyStatus = true or (:outcome is null and c.outcome is null) or c.outcome = :outcome)
            """)
    Page<MediationCase> findWithFilters(@Param("enrollmentId") Integer enrollmentId, @Param("anyStatus") boolean anyStatus,
                                        @Param("outcome") MediationCaseOutcome outcome, Pageable pageable);

    /** The live rows of these enrolments. */
    List<MediationCase> findByEnrollmentIdInAndDeletedFalse(Collection<Integer> enrollmentIds);
}
