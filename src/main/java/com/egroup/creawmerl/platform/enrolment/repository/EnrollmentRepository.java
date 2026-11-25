package com.egroup.creawmerl.platform.enrolment.repository;

import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Enrolment rows. A live enrolment is one that isn't deleted and whose record status is {@code ACTIVE};
 * {@code anyParticipant} / {@code participantIds} pairs are a search on the participant ({@code true} for none).
 */
public interface EnrollmentRepository extends JpaRepository<Enrollment, Integer> {

    /** The enrolment a replayed app request already made. */
    Optional<Enrollment> findByClientId(String clientId);

    /** The participant's enrolment in the pillar, deleted or not: the unique key covers both. */
    Optional<Enrollment> findByParticipantIdAndPillarId(int participantId, int pillarId);

    Optional<Enrollment> findByParticipantIdAndPillarIdAndDeletedFalse(int participantId, int pillarId);

    boolean existsByOrganisationIdAndPillarIdAndDeletedFalse(int organisationId, int pillarId);

    @Query("""
            select e from Enrollment e
            where e.participantId in :participantIds and e.deleted = false and e.status = 'ACTIVE'
            order by e.pillarId
            """)
    List<Enrollment> findLiveByParticipantIds(@Param("participantIds") Collection<Integer> participantIds);

    @Query("select distinct e.participantId from Enrollment e where e.pillarId = :pillarId and e.participantId is not null and e.deleted = false and e.status = 'ACTIVE'")
    Set<Integer> findParticipantIdsLiveIn(@Param("pillarId") int pillarId);

    /** Participants with a live enrolment, none of them in {@code pillarIds} (which must not be empty). */
    @Query("""
            select distinct e.participantId from Enrollment e
            where e.participantId is not null and e.deleted = false and e.status = 'ACTIVE'
              and e.participantId not in (
                  select inside.participantId from Enrollment inside
                  where inside.participantId is not null and inside.deleted = false and inside.status = 'ACTIVE'
                    and inside.pillarId in :pillarIds)
            """)
    Set<Integer> findParticipantIdsLiveOnlyOutside(@Param("pillarIds") Collection<Integer> pillarIds);

    @Query("select distinct e.participantId from Enrollment e where e.participantId is not null and e.deleted = false and e.status = 'ACTIVE'")
    Set<Integer> findParticipantIdsLiveAnywhere();

    /** The pillar's live enrolments, participant and organisation ones alike, for its summary counts. */
    @Query("""
            select new com.egroup.creawmerl.platform.enrolment.repository.LiveEnrollmentRow(
                   e.id, e.participantId, e.organisationId, e.enrollmentStatus, e.currentStageId)
            from Enrollment e where e.pillarId = :pillarId and e.deleted = false and e.status = 'ACTIVE'
            """)
    List<LiveEnrollmentRow> findLiveRowsIn(@Param("pillarId") int pillarId);

    /** Live participant enrolment ids for a pillar, for a consuming module's scoped list query. */
    @Query("select e.id from Enrollment e where e.pillarId = :pillarId and e.participantId is not null and e.deleted = false and e.status = 'ACTIVE'")
    List<Integer> findLiveParticipantEnrollmentIdsIn(@Param("pillarId") int pillarId);

    /** Live participant enrolments in some pillars and, unless {@code anyParticipant}, of some participants. */
    @Query("""
            select e from Enrollment e
            where e.participantId is not null and e.deleted = false and e.status = 'ACTIVE'
              and (:allPillars = true or e.pillarId in :pillarIds)
              and (:anyParticipant = true or e.participantId in :participantIds)
            """)
    List<Enrollment> findLiveParticipantEnrollments(@Param("allPillars") boolean allPillars, @Param("pillarIds") Collection<Integer> pillarIds,
                                                    @Param("anyParticipant") boolean anyParticipant,
                                                    @Param("participantIds") Collection<Integer> participantIds, Pageable pageable);

    @Query("select e.id from Enrollment e where e.participantId in :participantIds")
    Set<Integer> findIdsByParticipantIds(@Param("participantIds") Collection<Integer> participantIds);

    /** The field app's caseload: the pillar's live participant enrolments, by optional pillar status and participant search. */
    @Query("""
            select e from Enrollment e
            where e.pillarId = :pillarId and e.participantId is not null and e.deleted = false and e.status = 'ACTIVE'
              and (:enrollmentStatus is null or e.enrollmentStatus = :enrollmentStatus)
              and (:anyParticipant = true or e.participantId in :participantIds)
            """)
    Page<Enrollment> findCaseload(@Param("pillarId") int pillarId, @Param("enrollmentStatus") EnrollmentStatus enrollmentStatus,
                                  @Param("anyParticipant") boolean anyParticipant, @Param("participantIds") Collection<Integer> participantIds,
                                  Pageable pageable);

    /**
     * The portal register: the pillar's enrolments that aren't deleted, by optional record status, a search on
     * who is enrolled, {@code enrollmentStatus}, current stage and a pillar-specific risk-matched id set.
     */
    @Query("""
            select e from Enrollment e
            where e.pillarId = :pillarId and e.deleted = false
              and (:status is null or e.status = :status)
              and (:anyone = true or e.participantId in :participantIds or e.organisationId in :organisationIds)
              and (:enrollmentStatus is null or e.enrollmentStatus = :enrollmentStatus)
              and (:currentStageId is null or e.currentStageId = :currentStageId)
              and (:anyRisk = true or e.id in :riskEnrollmentIds)
            """)
    Page<Enrollment> findRegister(@Param("pillarId") int pillarId, @Param("status") String status, @Param("anyone") boolean anyone,
                                  @Param("participantIds") Collection<Integer> participantIds,
                                  @Param("organisationIds") Collection<Integer> organisationIds,
                                  @Param("enrollmentStatus") EnrollmentStatus enrollmentStatus,
                                  @Param("currentStageId") Integer currentStageId, @Param("anyRisk") boolean anyRisk,
                                  @Param("riskEnrollmentIds") Collection<Integer> riskEnrollmentIds, Pageable pageable);

    /** The register's {@code enrollmentStatus} facet: counts over the same rows as {@link #findRegister}, ignoring any {@code enrollmentStatus} filter. */
    @Query("""
            select e.enrollmentStatus, count(e) from Enrollment e
            where e.pillarId = :pillarId and e.deleted = false
              and (:status is null or e.status = :status)
              and (:anyone = true or e.participantId in :participantIds or e.organisationId in :organisationIds)
              and (:currentStageId is null or e.currentStageId = :currentStageId)
              and (:anyRisk = true or e.id in :riskEnrollmentIds)
            group by e.enrollmentStatus
            """)
    List<Object[]> countByEnrollmentStatus(@Param("pillarId") int pillarId, @Param("status") String status, @Param("anyone") boolean anyone,
                                           @Param("participantIds") Collection<Integer> participantIds,
                                           @Param("organisationIds") Collection<Integer> organisationIds,
                                           @Param("currentStageId") Integer currentStageId, @Param("anyRisk") boolean anyRisk,
                                           @Param("riskEnrollmentIds") Collection<Integer> riskEnrollmentIds);

    /** The register's {@code currentStageCode} facet: counts over the same rows as {@link #findRegister}, ignoring any {@code currentStageCode} filter. */
    @Query("""
            select e.currentStageId, count(e) from Enrollment e
            where e.pillarId = :pillarId and e.deleted = false
              and (:status is null or e.status = :status)
              and (:anyone = true or e.participantId in :participantIds or e.organisationId in :organisationIds)
              and (:enrollmentStatus is null or e.enrollmentStatus = :enrollmentStatus)
              and (:anyRisk = true or e.id in :riskEnrollmentIds)
            group by e.currentStageId
            """)
    List<Object[]> countByCurrentStage(@Param("pillarId") int pillarId, @Param("status") String status, @Param("anyone") boolean anyone,
                                       @Param("participantIds") Collection<Integer> participantIds,
                                       @Param("organisationIds") Collection<Integer> organisationIds,
                                       @Param("enrollmentStatus") EnrollmentStatus enrollmentStatus, @Param("anyRisk") boolean anyRisk,
                                       @Param("riskEnrollmentIds") Collection<Integer> riskEnrollmentIds);
}
