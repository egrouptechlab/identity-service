package com.egroup.creawmerl.platform.pipeline.service;

import com.egroup.creawmerl.platform.pipeline.dto.PipelineStagesResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.mapper.StageDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.model.PipelineDefinition;
import com.egroup.creawmerl.platform.pipeline.model.StageDefinition;
import com.egroup.creawmerl.platform.pipeline.repository.PipelineDefinitionRepository;
import com.egroup.creawmerl.platform.pipeline.repository.StageDefinitionRepository;
import com.egroup.creawmerl.shared.model.RecordStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Read access to pipelines and stages for other modules: the field pipelines {@code /references}
 * serves, and the stages the enrolment stage engine moves through. A pillar's field pipeline is its
 * newest active pipeline from version 2, the version the field app's stages were introduced in;
 * older pipelines (WROS's version 1) are portal-only.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PipelineService {

    /** Pipelines from this version up are used by the field app, so their stages can't be removed. */
    static final int FIRST_FIELD_VERSION = 2;

    private final PipelineDefinitionRepository pipelineRepository;
    private final StageDefinitionRepository stageRepository;
    private final StageDefinitionMapper stageMapper;

    /** Each field pillar's newest pipeline with its active stages, as {@code /references} serves them. */
    public List<PipelineStagesResponseDto> listFieldPipelines() {
        Map<Integer, PipelineDefinition> newestByPillar = new LinkedHashMap<>();
        pipelineRepository.findActiveFromVersion(FIRST_FIELD_VERSION).forEach(p -> newestByPillar.putIfAbsent(p.getPillarId(), p));
        Map<Integer, List<StageResponseDto>> stagesByPipeline = findActiveStages(newestByPillar.values().stream().map(PipelineDefinition::getId).toList());

        return newestByPillar.values().stream()
                .map(p -> new PipelineStagesResponseDto(p.getId(), p.getName(), p.getPillarId(), p.getVersion(), stagesByPipeline.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    /** The pillar's active pipeline with the highest version, with its active stages in step order. */
    public Optional<PipelineStagesResponseDto> findActivePipeline(final int pillarId) {
        return pipelineRepository.findFirstByPillarIdAndDeletedFalseAndStatusOrderByVersionDesc(pillarId, RecordStatus.ACTIVE.name())
                .map(pipeline -> new PipelineStagesResponseDto(pipeline.getId(), pipeline.getName(), pipeline.getPillarId(), pipeline.getVersion(), listActiveStages(pipeline.getId())));
    }

    /** The pipeline's active stage with {@code code}. */
    public Optional<StageResponseDto> findStageByCode(final int pipelineId, final String code) {
        return listActiveStages(pipelineId).stream().filter(stage -> stage.code().equals(code)).findFirst();
    }

    /**
     * The first active stage after step {@code afterStepNo} that isn't skipped; empty once the last
     * stage is reached (mobile contract, Enrolments).
     */
    public Optional<StageResponseDto> findNextStage(final int pipelineId, final int afterStepNo, final Collection<String> skippedCodes) {
        return listActiveStages(pipelineId).stream()
                .filter(stage -> stage.stepNo() > afterStepNo && !skippedCodes.contains(stage.code()))
                .findFirst();
    }

    /** The stages with these ids, removed or retired ones included, by id: the stages enrolments and events point to. */
    public Map<Integer, StageResponseDto> findStages(final Collection<Integer> stageIds) {
        return stageRepository.findAllById(stageIds).stream()
                .collect(Collectors.toMap(StageDefinition::getId, stageMapper::toStageDto));
    }

    private List<StageResponseDto> listActiveStages(final int pipelineId) {
        return stageRepository.findByPipelineIdAndDeletedFalseOrderByStepNo(pipelineId).stream()
                .filter(StageDefinition::isActive)
                .map(stageMapper::toStageDto)
                .toList();
    }

    private Map<Integer, List<StageResponseDto>> findActiveStages(final Collection<Integer> pipelineIds) {
        return stageRepository.findByPipelineIdInAndDeletedFalseOrderByStepNo(pipelineIds).stream()
                .filter(StageDefinition::isActive)
                .collect(Collectors.groupingBy(StageDefinition::getPipelineId, Collectors.mapping(stageMapper::toStageDto, Collectors.toList())));
    }
}
