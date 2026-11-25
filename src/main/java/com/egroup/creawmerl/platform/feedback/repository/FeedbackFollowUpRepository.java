package com.egroup.creawmerl.platform.feedback.repository;

import com.egroup.creawmerl.platform.feedback.model.FeedbackFollowUp;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Follow-up rows, one per problem report or call-back request. */
public interface FeedbackFollowUpRepository extends JpaRepository<FeedbackFollowUp, Integer> {

    Optional<FeedbackFollowUp> findByFeedbackId(int feedbackId);

    List<FeedbackFollowUp> findByFeedbackIdIn(Collection<Integer> feedbackIds);
}
