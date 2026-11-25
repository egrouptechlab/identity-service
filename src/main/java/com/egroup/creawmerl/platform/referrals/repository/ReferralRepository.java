package com.egroup.creawmerl.platform.referrals.repository;

import com.egroup.creawmerl.platform.referrals.model.Referral;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Referral rows. A caller's referrals are those whose from- or to-pillar is in {@code pillarIds} (every
 * pillar when {@code allPillars}); {@code anyEnrollment} / {@code enrollmentIds} narrow them to some enrolments.
 */
public interface ReferralRepository extends JpaRepository<Referral, Integer> {

    /** The referral a replayed app request already made. */
    Optional<Referral> findByClientId(String clientId);

    /** Whether one of these enrolments has a referral with {@code status}: the active-referral check. */
    boolean existsByEnrollmentIdInAndStatusAndDeletedFalse(Collection<Integer> enrollmentIds, String status);

    @Query("""
            select r from Referral r
            where r.deleted = false
              and (:allPillars = true or r.fromPillarId in :pillarIds or r.toPillarId in :pillarIds)
              and (:status is null or r.status = :status)
              and (:anyEnrollment = true or r.enrollmentId in :enrollmentIds)
            """)
    Page<Referral> findVisible(@Param("allPillars") boolean allPillars, @Param("pillarIds") Collection<Integer> pillarIds,
                               @Param("status") String status, @Param("anyEnrollment") boolean anyEnrollment,
                               @Param("enrollmentIds") Collection<Integer> enrollmentIds, Pageable pageable);

    /** The count per status over the same rows as {@link #findVisible} without the status filter. */
    @Query("""
            select r.status, count(r) from Referral r
            where r.deleted = false
              and (:allPillars = true or r.fromPillarId in :pillarIds or r.toPillarId in :pillarIds)
              and (:anyEnrollment = true or r.enrollmentId in :enrollmentIds)
            group by r.status
            """)
    List<Object[]> countVisibleByStatus(@Param("allPillars") boolean allPillars, @Param("pillarIds") Collection<Integer> pillarIds,
                                        @Param("anyEnrollment") boolean anyEnrollment, @Param("enrollmentIds") Collection<Integer> enrollmentIds);
}
