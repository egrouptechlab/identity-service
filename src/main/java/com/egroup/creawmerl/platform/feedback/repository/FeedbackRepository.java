package com.egroup.creawmerl.platform.feedback.repository;

import com.egroup.creawmerl.platform.feedback.dto.FeedbackQuery;
import com.egroup.creawmerl.platform.feedback.dto.RatedSubject;
import com.egroup.creawmerl.platform.feedback.model.Feedback;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Feedback rows. Lists show active rows (a replaced rating is {@code INACTIVE}) whose pillar the caller
 * may read, and rows with no pillar.
 */
public interface FeedbackRepository extends JpaRepository<Feedback, Integer> {

    /** The row a retried submission already made. */
    Optional<Feedback> findBySourceRef(String sourceRef);

    boolean existsByReference(String reference);

    /** The participant's live ratings of one subject, which a newer rating replaces. */
    @Query("""
            select f from Feedback f
            where f.deleted = false and f.status = 'ACTIVE'
              and f.feedbackType = com.egroup.creawmerl.platform.feedback.model.FeedbackType.SESSION_RATING
              and f.participantId = :participantId and f.subjectType = :subjectType and f.subjectId = :subjectId
            """)
    List<Feedback> findActiveRatings(@Param("participantId") int participantId, @Param("subjectType") FeedbackSubject subjectType,
                                     @Param("subjectId") int subjectId);

    /** Every subject the participant has a live rating for, so the channels list only what they haven't rated. */
    @Query("""
            select new com.egroup.creawmerl.platform.feedback.dto.RatedSubject(f.subjectType, f.subjectId) from Feedback f
            where f.deleted = false and f.status = 'ACTIVE'
              and f.feedbackType = com.egroup.creawmerl.platform.feedback.model.FeedbackType.SESSION_RATING
              and f.participantId = :participantId
            """)
    List<RatedSubject> findRatedSubjects(@Param("participantId") int participantId);

    @Query("""
            select f from Feedback f
            where f.deleted = false and f.status = 'ACTIVE'
              and (:#{#q.allPillars} = true or f.pillarId is null or f.pillarId in :#{#q.pillarIds})
              and (:#{#q.type} is null or f.feedbackType = :#{#q.type})
              and (:#{#q.channel} is null or f.sourceChannel = :#{#q.channel})
              and (:#{#q.pillarId} is null or f.pillarId = :#{#q.pillarId})
              and (:#{#q.partnerInstitutionId} is null or f.partnerInstitutionId = :#{#q.partnerInstitutionId})
              and (:#{#q.countyId} is null or f.countyId = :#{#q.countyId})
              and (:#{#q.identifiedBy} is null or f.identifiedBy = :#{#q.identifiedBy})
              and (:#{#q.from} is null or f.submittedAt >= :#{#q.from})
              and (:#{#q.to} is null or f.submittedAt < :#{#q.to})
              and (:#{#q.reference} is null or f.reference = :#{#q.reference})
              and (:#{#q.followUpStatus} is null or exists (
                    select 1 from FeedbackFollowUp u where u.feedbackId = f.id and u.status = :#{#q.followUpStatus}))
              and (:#{#q.assignedTo} is null or exists (
                    select 1 from FeedbackFollowUp u where u.feedbackId = f.id and u.assignedTo = :#{#q.assignedTo}))
            """)
    Page<Feedback> findVisible(@Param("q") FeedbackQuery query, Pageable pageable);

    /** The follow-up count per status over the rows {@link #findVisible} returns, without its follow-up status filter. */
    @Query("""
            select u.status, count(u) from FeedbackFollowUp u, Feedback f
            where u.feedbackId = f.id and u.deleted = false
              and f.deleted = false and f.status = 'ACTIVE'
              and (:#{#q.allPillars} = true or f.pillarId is null or f.pillarId in :#{#q.pillarIds})
              and (:#{#q.type} is null or f.feedbackType = :#{#q.type})
              and (:#{#q.channel} is null or f.sourceChannel = :#{#q.channel})
              and (:#{#q.pillarId} is null or f.pillarId = :#{#q.pillarId})
              and (:#{#q.partnerInstitutionId} is null or f.partnerInstitutionId = :#{#q.partnerInstitutionId})
              and (:#{#q.countyId} is null or f.countyId = :#{#q.countyId})
              and (:#{#q.identifiedBy} is null or f.identifiedBy = :#{#q.identifiedBy})
              and (:#{#q.from} is null or f.submittedAt >= :#{#q.from})
              and (:#{#q.to} is null or f.submittedAt < :#{#q.to})
              and (:#{#q.reference} is null or f.reference = :#{#q.reference})
              and (:#{#q.assignedTo} is null or u.assignedTo = :#{#q.assignedTo})
            group by u.status
            """)
    List<Object[]> countVisibleByFollowUpStatus(@Param("q") FeedbackQuery query);
}
