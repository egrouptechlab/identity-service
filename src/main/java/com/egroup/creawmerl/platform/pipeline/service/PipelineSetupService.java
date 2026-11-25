package com.egroup.creawmerl.platform.pipeline.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.CreatePipelineDto;
import com.egroup.creawmerl.platform.pipeline.dto.PipelineDefinitionResponseDto;
import com.egroup.creawmerl.platform.pipeline.mapper.PipelineDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.mapper.StageDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.model.PipelineDefinition;
import com.egroup.creawmerl.platform.pipeline.model.StageDefinition;
import com.egroup.creawmerl.platform.pipeline.repository.PipelineDefinitionRepository;
import com.egroup.creawmerl.platform.pipeline.repository.StageDefinitionRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.egroup.creawmerl.platform.pipeline.service.StageNames.requireName;
import static com.egroup.creawmerl.shared.lookup.LookupRules.generateCode;

/**
 * Creating a pillar's pipeline (portal contract, Pipelines): only for an active pillar that has no
 * pipeline yet, with a first and a last stage at steps 1 and 2. A new pipeline is version 1, a
 * portal pipeline; field pipelines start at version 2.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PipelineSetupService {

    private static final int PORTAL_VERSION = 1;

    private final PipelineDefinitionRepository pipelineRepository;
    private final StageDefinitionRepository stageRepository;
    private final PillarService pillarService;
    private final PermissionEvaluator permissionEvaluator;
    private final PipelineDefinitionMapper pipelineMapper;
    private final StageDefinitionMapper stageMapper;

    /**
     * Uses global {@code WRITE} or {@code UPDATE} HTTP method gates. 422 when a name is out of range, the two stage names match, the
     * pillar isn't active or it already has a pipeline. Returns the pipeline with its two stages.
     */
    @Auditable
    @Transactional
    public PipelineDefinitionResponseDto createPipeline(final CreatePipelineDto dto) {
        String name = requireName("name", dto.name());
        String firstName = requireName("first_stage", dto.firstStage());
        String lastName = requireName("last_stage", dto.lastStage());
        if (firstName.equalsIgnoreCase(lastName)) {
            throw ValidationException.field("last_stage", "The last stage needs a different name from the first.");
        }
        if (!pillarService.isActive(dto.pillarId())) {
            throw ValidationException.field("pillar_id", "Choose an active pillar.");
        }
        if (pipelineRepository.existsByPillarIdAndDeletedFalse(dto.pillarId())) {
            throw ValidationException.field("pillar_id", "A pipeline already exists for this pillar.");
        }

        PipelineDefinition pipeline = new PipelineDefinition();
        pipeline.setPillarId(dto.pillarId());
        pipeline.setName(name);
        pipeline.setVersion(PORTAL_VERSION);
        pipelineRepository.saveAndFlush(pipeline);

        StageDefinition first = newStage(pipeline.getId(), 1, firstName, generateCode(firstName, code -> false));
        StageDefinition last = newStage(pipeline.getId(), 2, lastName, generateCode(lastName, first.getCode()::equals));
        stageRepository.saveAllAndFlush(List.of(first, last));
        log.info("[PIPELINE][Create] pipeline created: pipelineId={}, pillarId={}", pipeline.getId(), dto.pillarId());
        return pipelineMapper.toDto(pipeline, List.of(stageMapper.toDto(first), stageMapper.toDto(last)));
    }

    private static StageDefinition newStage(final int pipelineId, final int stepNo, final String name, final String code) {
        StageDefinition stage = new StageDefinition();
        stage.setPipelineId(pipelineId);
        stage.setStepNo(stepNo);
        stage.setName(name);
        stage.setCode(code);
        return stage;
    }
}
