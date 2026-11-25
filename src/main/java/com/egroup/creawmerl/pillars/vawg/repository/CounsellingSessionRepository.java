package com.egroup.creawmerl.pillars.vawg.repository;

import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Data access for {@code CounsellingSession}. */
public interface CounsellingSessionRepository extends JpaRepository<CounsellingSession, Integer> {

    /** The session a replayed app record already logged. */
    Optional<CounsellingSession> findByClientId(String clientId);

    /** The highest session number of the enrolment, removed sessions included, or 0. */
    @Query("select coalesce(max(s.sessionNo), 0) from CounsellingSession s where s.enrollmentId = :enrollmentId")
    int findLastSessionNo(@Param("enrollmentId") int enrollmentId);

    /** The enrolment's live sessions, in number order. */
    List<CounsellingSession> findByEnrollmentIdAndDeletedFalseOrderBySessionNoAsc(int enrollmentId);

    /** Whether the enrolment has a session that isn't removed. */
    boolean existsByEnrollmentIdAndDeletedFalse(int enrollmentId);

    @Query("""
            select s from CounsellingSession s
            where s.deleted = false
              and (:enrollmentId is null or s.enrollmentId = :enrollmentId)
            """)
    Page<CounsellingSession> findWithFilters(@Param("enrollmentId") Integer enrollmentId, Pageable pageable);

    /** The live rows of these enrolments. */
    List<CounsellingSession> findByEnrollmentIdInAndDeletedFalse(Collection<Integer> enrollmentIds);
}
