package com.egroup.creawmerl.pillars.wros.repository;

import com.egroup.creawmerl.pillars.wros.model.AssessmentCriterion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssessmentCriterionRepository extends JpaRepository<AssessmentCriterion, Integer> {

    Optional<AssessmentCriterion> findByIdAndDeletedFalseAndStatus(int id, String status);

    Optional<AssessmentCriterion> findByIdAndDeletedFalse(int id);

    List<AssessmentCriterion> findByInstrumentIdAndDeletedFalseAndStatusOrderBySortOrderAscIdAsc(int instrumentId, String status);
}
