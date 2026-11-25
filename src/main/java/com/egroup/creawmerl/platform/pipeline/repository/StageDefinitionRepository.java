package com.egroup.creawmerl.platform.pipeline.repository;

import com.egroup.creawmerl.platform.pipeline.model.StageDefinition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/** Queries over {@code stage_definition}; the ordered lists are in step order and leave out removed stages. */
public interface StageDefinitionRepository extends JpaRepository<StageDefinition, Integer> {

    List<StageDefinition> findByPipelineIdInAndDeletedFalseOrderByStepNo(Collection<Integer> pipelineIds);

    List<StageDefinition> findByPipelineIdAndDeletedFalseOrderByStepNo(int pipelineId);

    Page<StageDefinition> findByPipelineIdAndDeletedFalse(int pipelineId, Pageable pageable);

    /** Whether the pipeline has a stage with {@code code}, removed stages included. */
    boolean existsByPipelineIdAndCode(int pipelineId, String code);

    /**
     * Moves these stages to minus their id, so renumbering never clashes with the unique
     * {@code (pipeline_id, step_no)}. A bulk update: the stages' own updates, written afterwards,
     * are the ones audited.
     */
    @Modifying
    @Query("update StageDefinition s set s.stepNo = -s.id where s.id in :ids")
    void moveAside(@Param("ids") Collection<Integer> ids);
}
