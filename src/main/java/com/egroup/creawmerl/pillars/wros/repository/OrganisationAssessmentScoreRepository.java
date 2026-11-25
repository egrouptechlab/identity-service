package com.egroup.creawmerl.pillars.wros.repository;

import com.egroup.creawmerl.pillars.wros.model.OrganisationAssessmentScore;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface OrganisationAssessmentScoreRepository extends JpaRepository<OrganisationAssessmentScore, Integer> {

    boolean existsByAssessmentIdAndCriterionId(int assessmentId, int criterionId);

    List<OrganisationAssessmentScore> findByAssessmentIdInAndDeletedFalseOrderById(Collection<Integer> assessmentIds);

    List<OrganisationAssessmentScore> findByAssessmentIdAndDeletedFalseOrderById(int assessmentId);
}
