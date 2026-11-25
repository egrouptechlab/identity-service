package com.egroup.creawmerl.platform.enrolment.repository;

import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Stage event rows. Field submissions are the events not captured on the portal, in the pillars of
 * {@code pillarIds} unless {@code allPillars} is {@code true}.
 */
public interface ParticipantStageEventRepository extends JpaRepository<ParticipantStageEvent, Integer> {

    /** The event a replayed app request already recorded. */
    Optional<ParticipantStageEvent> findByLocalRef(String localRef);

    /** The enrolment's events, oldest first, from which skipped and closed stages are worked out. */
    List<ParticipantStageEvent> findByEnrollmentIdAndDeletedFalseOrderByEventDateAscIdAsc(int enrollmentId);

    Page<ParticipantStageEvent> findByEnrollmentIdAndDeletedFalse(int enrollmentId, Pageable pageable);

    List<ParticipantStageEvent> findByEnrollmentIdInAndDeletedFalse(Collection<Integer> enrollmentIds);

    @Query("""
            select ev from ParticipantStageEvent ev, Enrollment e
            where ev.enrollmentId = e.id and ev.deleted = false and ev.sourceChannel <> :portal
              and (:allPillars = true or e.pillarId in :pillarIds)
              and (:pillarId is null or e.pillarId = :pillarId)
              and (:stageEventStatus is null or ev.stageEventStatus = :stageEventStatus)
              and (:anyone = true or e.participantId in :participantIds or e.organisationId in :organisationIds)
            """)
    Page<ParticipantStageEvent> findFieldSubmissions(@Param("portal") SourceChannel portal, @Param("allPillars") boolean allPillars,
                                                     @Param("pillarIds") Collection<Integer> pillarIds, @Param("pillarId") Integer pillarId,
                                                     @Param("stageEventStatus") StageEventStatus stageEventStatus, @Param("anyone") boolean anyone,
                                                     @Param("participantIds") Collection<Integer> participantIds,
                                                     @Param("organisationIds") Collection<Integer> organisationIds, Pageable pageable);

    /** The field submissions' count per review status, over the same rows as {@link #findFieldSubmissions} without the status filter. */
    @Query("""
            select ev.stageEventStatus, count(ev) from ParticipantStageEvent ev, Enrollment e
            where ev.enrollmentId = e.id and ev.deleted = false and ev.sourceChannel <> :portal
              and (:allPillars = true or e.pillarId in :pillarIds)
              and (:pillarId is null or e.pillarId = :pillarId)
              and (:anyone = true or e.participantId in :participantIds or e.organisationId in :organisationIds)
            group by ev.stageEventStatus
            """)
    List<Object[]> countFieldSubmissionsByStatus(@Param("portal") SourceChannel portal, @Param("allPillars") boolean allPillars,
                                                 @Param("pillarIds") Collection<Integer> pillarIds, @Param("pillarId") Integer pillarId,
                                                 @Param("anyone") boolean anyone, @Param("participantIds") Collection<Integer> participantIds,
                                                 @Param("organisationIds") Collection<Integer> organisationIds);
}
