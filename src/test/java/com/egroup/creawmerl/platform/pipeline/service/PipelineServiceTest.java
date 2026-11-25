package com.egroup.creawmerl.platform.pipeline.service;

import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.mapper.StageDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.model.StageDefinition;
import com.egroup.creawmerl.platform.pipeline.repository.PipelineDefinitionRepository;
import com.egroup.creawmerl.platform.pipeline.repository.StageDefinitionRepository;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.egroup.creawmerl.platform.pipeline.PipelineRows.pipeline;
import static com.egroup.creawmerl.platform.pipeline.PipelineRows.stages;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PipelineService: pipelines and stages for other modules")
class PipelineServiceTest {

    @Mock
    private PipelineDefinitionRepository pipelineRepository;
    @Mock
    private StageDefinitionRepository stageRepository;
    @Spy
    private StageDefinitionMapper stageMapper;
    @InjectMocks
    private PipelineService service;

    /** VAWG's field pipeline 6: intake, an optional referral step, a retired step, then closure. */
    private void vawgFieldPipeline() {
        List<StageDefinition> stages = stages(6, 46, "INTAKE", "SERVICE_REFERRAL", "OLD_STEP", "CLOSURE");
        stages.get(1).setOptional(true);
        stages.get(2).setStatus(RecordStatus.INACTIVE.name());
        when(stageRepository.findByPipelineIdAndDeletedFalseOrderByStepNo(6)).thenReturn(stages);
    }

    @Test
    @DisplayName("the active pipeline is the pillar's highest active version, with its active stages in order")
    void activePipeline() {
        when(pipelineRepository.findFirstByPillarIdAndDeletedFalseAndStatusOrderByVersionDesc(1, RecordStatus.ACTIVE.name()))
                .thenReturn(Optional.of(pipeline(6, 1, 2)));
        vawgFieldPipeline();

        var pipeline = service.findActivePipeline(1).orElseThrow();

        assertThat(pipeline.pipelineId()).isEqualTo(6);
        assertThat(pipeline.version()).isEqualTo(2);
        assertThat(pipeline.stages()).extracting(StageResponseDto::code).containsExactly("INTAKE", "SERVICE_REFERRAL", "CLOSURE");
    }

    @Test
    @DisplayName("a pillar with no active pipeline has none")
    void noPipeline() {
        when(pipelineRepository.findFirstByPillarIdAndDeletedFalseAndStatusOrderByVersionDesc(4, RecordStatus.ACTIVE.name())).thenReturn(Optional.empty());

        assertThat(service.findActivePipeline(4)).isEmpty();
    }

    @Test
    @DisplayName("a stage is found by code among the active stages only")
    void stageByCode() {
        vawgFieldPipeline();

        assertThat(service.findStageByCode(6, "SERVICE_REFERRAL")).map(StageResponseDto::optional).contains(true);
        assertThat(service.findStageByCode(6, "OLD_STEP")).isEmpty();
        assertThat(service.findStageByCode(6, "NOPE")).isEmpty();
    }

    @Test
    @DisplayName("the next stage passes over skipped and retired stages, and there is none after the last")
    void nextStage() {
        vawgFieldPipeline();

        assertThat(service.findNextStage(6, 1, Set.of())).map(StageResponseDto::code).contains("SERVICE_REFERRAL");
        assertThat(service.findNextStage(6, 1, Set.of("SERVICE_REFERRAL"))).map(StageResponseDto::code).contains("CLOSURE");
        assertThat(service.findNextStage(6, 4, Set.of())).isEmpty();
    }
}
