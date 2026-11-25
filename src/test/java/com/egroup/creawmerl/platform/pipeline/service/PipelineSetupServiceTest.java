package com.egroup.creawmerl.platform.pipeline.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.CreatePipelineDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageDefinitionResponseDto;
import com.egroup.creawmerl.platform.pipeline.mapper.PipelineDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.mapper.StageDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.model.PipelineDefinition;
import com.egroup.creawmerl.platform.pipeline.repository.PipelineDefinitionRepository;
import com.egroup.creawmerl.platform.pipeline.repository.StageDefinitionRepository;
import com.egroup.creawmerl.shared.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PipelineSetupService: POST /admin/pipelines")
class PipelineSetupServiceTest {

    /** Leadership: an active pillar with no pipeline yet. */
    private static final int LEADERSHIP = 4;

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
    private PipelineSetupService service;

    @BeforeEach
    void leadershipHasNoPipeline() {
        when(pillarService.isActive(LEADERSHIP)).thenReturn(true);
        when(pipelineRepository.existsByPillarIdAndDeletedFalse(LEADERSHIP)).thenReturn(false);
        when(pipelineRepository.saveAndFlush(any(PipelineDefinition.class))).thenAnswer(call -> {
            PipelineDefinition pipeline = call.getArgument(0);
            pipeline.setId(10);
            return pipeline;
        });
    }

    private static CreatePipelineDto create(final String first, final String last) {
        return new CreatePipelineDto(LEADERSHIP, " Leadership pathway ", first, last);
    }

    @Test
    @DisplayName("creates a version 1 pipeline with the first and last stages at steps 1 and 2, with codes from their names")
    void create() {
        var created = service.createPipeline(create(" Intake ", "Graduation"));

        assertThat(created.getName()).isEqualTo("Leadership pathway");
        assertThat(created.getVersion()).isEqualTo(1);
        assertThat(created.getStages()).extracting(StageDefinitionResponseDto::getStepNo).containsExactly(1, 2);
        assertThat(created.getStages()).extracting(StageDefinitionResponseDto::getCode).containsExactly("INTAKE", "GRADUATION");
        assertThat(created.getStages()).extracting(StageDefinitionResponseDto::getName).containsExactly("Intake", "Graduation");
        assertThat(created.getStages()).extracting(StageDefinitionResponseDto::getPipelineId).containsOnly(10);
    }

    @Test
    @DisplayName("two names with the same code get distinct codes")
    void distinctCodes() {
        assertThat(service.createPipeline(create("Check-in", "Check in!")).getStages())
                .extracting(StageDefinitionResponseDto::getCode).containsExactly("CHECK_IN", "CHECK_IN_2");
    }

    @Test
    @DisplayName("a pillar that already has a pipeline → 422, and nothing is saved")
    void onePerPillar() {
        when(pipelineRepository.existsByPillarIdAndDeletedFalse(LEADERSHIP)).thenReturn(true);

        assertThatThrownBy(() -> service.createPipeline(create("Intake", "Graduation")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("already exists");
        verify(pipelineRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("an inactive pillar, the same first and last name (ignoring case) or a name out of range → 422")
    void rules() {
        assertThatThrownBy(() -> service.createPipeline(create("Intake", "INTAKE")))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("last_stage"));
        assertThatThrownBy(() -> service.createPipeline(create(" a ", "Graduation")))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("first_stage"));
        assertThatThrownBy(() -> service.createPipeline(create("Intake", "x".repeat(161))))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("last_stage"));
        assertThatThrownBy(() -> service.createPipeline(create("Intake", null)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("last_stage"));

        when(pillarService.isActive(LEADERSHIP)).thenReturn(false);
        assertThatThrownBy(() -> service.createPipeline(create("Intake", "Graduation")))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("pillar_id"));
        verify(pipelineRepository, never()).saveAndFlush(any());
    }
}
