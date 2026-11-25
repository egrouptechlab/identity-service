package com.egroup.creawmerl.platform.pipeline.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.PipelineDefinitionResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageDefinitionResponseDto;
import com.egroup.creawmerl.platform.pipeline.mapper.PipelineDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.mapper.StageDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.model.PipelineDefinition;
import com.egroup.creawmerl.platform.pipeline.model.StageDefinition;
import com.egroup.creawmerl.platform.pipeline.repository.PipelineDefinitionRepository;
import com.egroup.creawmerl.platform.pipeline.repository.StageDefinitionRepository;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.PillarOptionResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The pipeline configuration screens' reads under {@code /admin/pipelines} (portal contract,
 * Pipelines). Removed stages are left out; stages come in step order.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PipelineQueryService {

    private final PipelineDefinitionRepository pipelineRepository;
    private final StageDefinitionRepository stageRepository;
    private final PillarService pillarService;
    private final PipelineDefinitionMapper pipelineMapper;
    private final StageDefinitionMapper stageMapper;

    /** Pipelines matching the client filters; {@code includeStages} adds each one's stages. */
    public PaginatedResponseDto<PipelineDefinitionResponseDto> listPipelines(final FiltersDto filters, final boolean includeStages) {
        Page<PipelineDefinition> page = pipelineRepository.findWithFilters(filters, filters.toPageable());
        if (!includeStages) {
            return PaginatedResponseDto.from(page, pipeline -> pipelineMapper.toDto(pipeline, null));
        }
        Map<Integer, List<StageDefinitionResponseDto>> stagesByPipeline = stageRepository
                .findByPipelineIdInAndDeletedFalseOrderByStepNo(page.getContent().stream().map(PipelineDefinition::getId).toList()).stream()
                .collect(Collectors.groupingBy(StageDefinition::getPipelineId, Collectors.mapping(stageMapper::toDto, Collectors.toList())));
        return PaginatedResponseDto.from(page, pipeline -> pipelineMapper.toDto(pipeline, stagesByPipeline.getOrDefault(pipeline.getId(), List.of())));
    }

    /** One pipeline with its stages. */
    public PipelineDefinitionResponseDto getPipeline(final int pipelineId) {
        PipelineDefinition pipeline = loadConfigurable(pipelineId);
        return pipelineMapper.toDto(pipeline, stageRepository.findByPipelineIdAndDeletedFalseOrderByStepNo(pipelineId).stream().map(stageMapper::toDto).toList());
    }

    /** A page of the pipeline's stages, in step order. */
    public PaginatedResponseDto<StageDefinitionResponseDto> listStages(final int pipelineId, final FiltersDto filters) {
        loadConfigurable(pipelineId);
        PageRequest pageable = PageRequest.of(filters.getPage() - 1, filters.getPageSize(), Sort.by("stepNo"));
        return PaginatedResponseDto.from(stageRepository.findByPipelineIdAndDeletedFalse(pipelineId, pageable), stageMapper::toDto);
    }

    /** The active pillars whose pipelines the caller may configure. */
    public List<PillarOptionResponseDto> listConfigurablePillars() {
        return pillarService.listActivePillarOptions();
    }

    /** The pipeline, or 404 when it does not exist. */
    private PipelineDefinition loadConfigurable(final int pipelineId) {
        PipelineDefinition pipeline = pipelineRepository.findById(pipelineId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        return pipeline;
    }

}
