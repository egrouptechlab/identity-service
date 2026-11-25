package com.egroup.creawmerl.platform.pipeline.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.StageDefinitionResponseDto;
import com.egroup.creawmerl.platform.pipeline.mapper.PipelineDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.mapper.StageDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.repository.PipelineDefinitionRepository;
import com.egroup.creawmerl.platform.pipeline.repository.StageDefinitionRepository;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.platform.usermanagement.dto.PillarOptionResponseDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.platform.pipeline.PipelineRows.pipeline;
import static com.egroup.creawmerl.platform.pipeline.PipelineRows.stages;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PipelineQueryService: /admin/pipelines reads")
class PipelineQueryServiceTest {

    private static final FiltersDto FIRST_PAGE = new FiltersDto(null, null, null, null);

    @Mock
    private PipelineDefinitionRepository pipelineRepository;
    @Mock
    private StageDefinitionRepository stageRepository;
    @Mock
    private PillarService pillarService;
    @Spy
    private PipelineDefinitionMapper pipelineMapper;
    @Spy
    private StageDefinitionMapper stageMapper;
    @InjectMocks
    private PipelineQueryService service;

    @Test
    @DisplayName("the list honors client filters, and stages come only when asked for")
    void listInScope() {
        when(pipelineRepository.findWithFilters(eq(FIRST_PAGE), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(pipeline(6, 1, 2))));
        when(stageRepository.findByPipelineIdInAndDeletedFalseOrderByStepNo(List.of(6))).thenReturn(stages(6, 46, "INTAKE", "CLOSURE"));

        assertThat(service.listPipelines(FIRST_PAGE, false).items().getFirst().getStages()).isNull();
        assertThat(service.listPipelines(FIRST_PAGE, true).items().getFirst().getStages())
                .extracting(StageDefinitionResponseDto::getCode).containsExactly("INTAKE", "CLOSURE");
    }

    @Test
    @DisplayName("a pipeline in any pillar is readable; a missing or removed one → 404")
    void getAcrossPillars() {
        var vawg = pipeline(6, 1, 2);
        when(pipelineRepository.findById(6)).thenReturn(Optional.of(vawg));
        assertThat(service.getPipeline(6).getPillarId()).isEqualTo(1);

        var removed = pipeline(7, 2, 2);
        removed.setDeleted(true);
        when(pipelineRepository.findById(7)).thenReturn(Optional.of(removed));
        assertThatThrownBy(() -> service.getPipeline(7)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("one pipeline comes with its stages; the stage list pages them in step order")
    void getWithStages() {
        when(pipelineRepository.findById(6)).thenReturn(Optional.of(pipeline(6, 1, 2)));
        when(stageRepository.findByPipelineIdAndDeletedFalseOrderByStepNo(6)).thenReturn(stages(6, 46, "INTAKE", "CLOSURE"));
        when(stageRepository.findByPipelineIdAndDeletedFalse(eq(6), any(Pageable.class))).thenReturn(new PageImpl<>(stages(6, 46, "INTAKE")));

        assertThat(service.getPipeline(6).getStages()).extracting(StageDefinitionResponseDto::getStepNo).containsExactly(1, 2);
        service.listStages(6, FIRST_PAGE);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(stageRepository).findByPipelineIdAndDeletedFalse(eq(6), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("stepNo")).isNotNull();
    }

    @Test
    @DisplayName("all active pillars are available as domain configuration options")
    void configurablePillars() {
        when(pillarService.listActivePillarOptions()).thenReturn(List.of(new PillarOptionResponseDto(1, "VAWG", "VAWG"), new PillarOptionResponseDto(2, "WEE", "WEE")));

        assertThat(service.listConfigurablePillars()).extracting(PillarOptionResponseDto::id).containsExactly(1, 2);
    }
}
