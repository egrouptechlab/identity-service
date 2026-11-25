package com.egroup.creawmerl.pillars.wros.repository;

import com.egroup.creawmerl.pillars.wros.model.AssessmentDocumentCheck;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AssessmentDocumentCheckRepository extends JpaRepository<AssessmentDocumentCheck, Integer> {

    Optional<AssessmentDocumentCheck> findByIdAndDeletedFalse(int id);

    List<AssessmentDocumentCheck> findByAssessmentIdInAndDeletedFalseOrderById(Collection<Integer> assessmentIds);

    List<AssessmentDocumentCheck> findByAssessmentIdAndDeletedFalseOrderById(int assessmentId);
}
