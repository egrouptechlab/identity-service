package com.egroup.creawmerl.pillars.vawg.repository;

import com.egroup.creawmerl.pillars.vawg.model.MediationSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Data access for {@code MediationSession}. */
public interface MediationSessionRepository extends JpaRepository<MediationSession, Integer> {

    /** The sitting a replayed app record already logged. */
    Optional<MediationSession> findByClientId(String clientId);

    /** The highest sitting number of the mediation, removed sittings included, or 0. */
    @Query("select coalesce(max(s.sessionNo), 0) from MediationSession s where s.mediationCaseId = :mediationCaseId")
    int findLastSessionNo(@Param("mediationCaseId") int mediationCaseId);

    /** The live sittings of these mediations, in number order. */
    List<MediationSession> findByMediationCaseIdInAndDeletedFalseOrderBySessionNoAsc(Collection<Integer> mediationCaseIds);

    @Query("""
            select s from MediationSession s
            where s.deleted = false
              and (:mediationCaseId is null or s.mediationCaseId = :mediationCaseId)
              and (:enrollmentId is null or s.mediationCaseId in (select c.id from MediationCase c where c.enrollmentId = :enrollmentId))
            """)
    Page<MediationSession> findWithFilters(@Param("mediationCaseId") Integer mediationCaseId, @Param("enrollmentId") Integer enrollmentId,
                                           Pageable pageable);
}
