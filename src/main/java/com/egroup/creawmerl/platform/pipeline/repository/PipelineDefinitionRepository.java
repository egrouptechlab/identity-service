package com.egroup.creawmerl.platform.pipeline.repository;

import com.egroup.creawmerl.platform.pipeline.model.PipelineDefinition;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Queries over {@code pipeline_definition}; deleted rows are always left out. */
public interface PipelineDefinitionRepository extends JpaRepository<PipelineDefinition, Integer> {

    /** Active pipelines at {@code minVersion} or above, newest version first. */
    @Query("""
            select p from PipelineDefinition p
            where p.deleted = false and p.status = 'ACTIVE' and p.version >= :minVersion
            order by p.version desc
            """)
    List<PipelineDefinition> findActiveFromVersion(@Param("minVersion") int minVersion);

    /** The pillar's active pipeline with the highest version. */
    Optional<PipelineDefinition> findFirstByPillarIdAndDeletedFalseAndStatusOrderByVersionDesc(Integer pillarId, String status);

    /** Whether the pillar already has a pipeline, active or not. */
    boolean existsByPillarIdAndDeletedFalse(Integer pillarId);

    /**
     * Pipelines by optional status and name search, in all pillars ({@code allPillars}) or in
     * {@code pillarIds}, which must not be empty.
     */
    @Query("""
            select p from PipelineDefinition p
            where p.deleted = false
              and (:#{#filters.status} is null or p.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(p.name) like :#{#filters.searchPattern()})
            """)
    Page<PipelineDefinition> findWithFilters(@Param("filters") FiltersDto filters, Pageable pageable);
}
