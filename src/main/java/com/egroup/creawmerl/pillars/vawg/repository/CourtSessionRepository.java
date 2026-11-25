package com.egroup.creawmerl.pillars.vawg.repository;

import com.egroup.creawmerl.pillars.vawg.model.CourtSession;
import com.egroup.creawmerl.pillars.vawg.model.CourtSessionOutcome;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/** Data access for {@code CourtSession}. */
public interface CourtSessionRepository extends JpaRepository<CourtSession, Integer> {

    /** The highest sitting number of the case, removed sittings included, or 0. */
    @Query("select coalesce(max(s.sessionNo), 0) from CourtSession s where s.legalCaseId = :legalCaseId")
    int findLastSessionNo(@Param("legalCaseId") int legalCaseId);

    /** The live sittings of these cases, in number order. */
    List<CourtSession> findByLegalCaseIdInAndDeletedFalseOrderBySessionNoAsc(Collection<Integer> legalCaseIds);

    /** Whether the case has a live sitting with this outcome: a delivered judgment ends new sittings. */
    boolean existsByLegalCaseIdAndOutcomeAndDeletedFalse(int legalCaseId, CourtSessionOutcome outcome);

    @Query("""
            select s from CourtSession s
            where s.deleted = false
              and (:legalCaseId is null or s.legalCaseId = :legalCaseId)
              and (:enrollmentId is null or s.legalCaseId in (select c.id from LegalCase c where c.enrollmentId = :enrollmentId))
            """)
    Page<CourtSession> findWithFilters(@Param("legalCaseId") Integer legalCaseId, @Param("enrollmentId") Integer enrollmentId, Pageable pageable);
}
