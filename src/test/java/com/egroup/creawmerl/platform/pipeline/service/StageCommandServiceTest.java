package com.egroup.creawmerl.platform.pipeline.service;

import com.egroup.creawmerl.platform.pipeline.dto.StageCommandDto;
import com.egroup.creawmerl.platform.pipeline.mapper.StageDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.model.PipelineDefinition;
import com.egroup.creawmerl.platform.pipeline.model.StageAction;
import com.egroup.creawmerl.platform.pipeline.model.StageDefinition;
import com.egroup.creawmerl.platform.pipeline.model.StageDirection;
import com.egroup.creawmerl.platform.pipeline.repository.PipelineDefinitionRepository;
import com.egroup.creawmerl.platform.pipeline.repository.StageDefinitionRepository;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static com.egroup.creawmerl.platform.pipeline.PipelineRows.pipeline;
import static com.egroup.creawmerl.platform.pipeline.PipelineRows.stages;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("StageCommandService: PATCH /admin/pipelines/:id?operation=stage")
class StageCommandServiceTest {

    /** WROS's portal pipeline 5 (version 1) and VAWG's field pipeline 6 (version 2). */
    private static final int PORTAL = 5;
    private static final int FIELD = 6;

    @Mock
    private PipelineDefinitionRepository pipelineRepository;
    @Mock
    private StageDefinitionRepository stageRepository;
    @Spy
    private StageDefinitionMapper stageMapper;
    @InjectMocks
    private StageCommandService service;

    /** Stages 31, 32 and 33 of the portal pipeline, at steps 1 to 3; stages 46 and 47 of the field one. */
    private List<StageDefinition> portalStages;
    private List<StageDefinition> fieldStages;
    /** The live stages in the order last saved, the ids moved aside, and whether any stage had already changed when they were. */
    private List<StageDefinition> savedOrder = List.of();
    private final List<Integer> movedAside = new ArrayList<>();
    private boolean changedBeforeMoveAside;

    @BeforeEach
    void pipelines() {
        when(pipelineRepository.findById(PORTAL)).thenReturn(Optional.of(pipeline(PORTAL, 5, 1)));
        when(pipelineRepository.findById(FIELD)).thenReturn(Optional.of(pipeline(FIELD, 1, 2)));
        portalStages = stages(PORTAL, 31, "APPLICATION", "ASSESSMENT", "AWARD");
        when(stageRepository.findByPipelineIdAndDeletedFalseOrderByStepNo(PORTAL)).thenAnswer(call -> liveInStepOrder(portalStages));
        fieldStages = stages(FIELD, 46, "INTAKE", "CLOSURE");
        when(stageRepository.findByPipelineIdAndDeletedFalseOrderByStepNo(FIELD)).thenAnswer(call -> liveInStepOrder(fieldStages));
        doAnswer(call -> {
            Collection<Integer> ids = call.getArgument(0);
            movedAside.addAll(ids);
            changedBeforeMoveAside = portalStages.stream().anyMatch(stage -> stage.isDeleted() || stage.getStepNo() < 1);
            return null;
        }).when(stageRepository).moveAside(anyCollection());
        when(stageRepository.save(any(StageDefinition.class))).thenAnswer(call -> call.getArgument(0));
        when(stageRepository.saveAll(any())).thenAnswer(call -> {
            List<StageDefinition> saved = call.getArgument(0);
            savedOrder = List.copyOf(saved);
            return saved;
        });
    }

    /** What the query returns: the stages that aren't deleted, by step number. */
    private static List<StageDefinition> liveInStepOrder(final List<StageDefinition> stages) {
        return stages.stream().filter(stage -> !stage.isDeleted()).sorted(Comparator.comparingInt(StageDefinition::getStepNo)).toList();
    }

    private static StageCommandDto add(final String name, final Integer position) {
        return new StageCommandDto(StageAction.ADD, name, position, null, null);
    }

    private static StageCommandDto rename(final int stageId, final String name) {
        return new StageCommandDto(StageAction.RENAME, name, null, stageId, null);
    }

    private static StageCommandDto move(final int stageId, final StageDirection direction) {
        return new StageCommandDto(StageAction.MOVE, null, null, stageId, direction);
    }

    private static StageCommandDto remove(final int stageId) {
        return new StageCommandDto(StageAction.REMOVE, null, null, stageId, null);
    }

    private List<String> codesInOrder() {
        return savedOrder.stream().map(StageDefinition::getCode).toList();
    }

    /** The saved live stages are numbered 1 to n in their order. */
    private void assertNumberedOneToN() {
        assertThat(savedOrder).extracting(StageDefinition::getStepNo).isEqualTo(IntStream.rangeClosed(1, savedOrder.size()).boxed().toList());
    }

    private static String fieldOf(final ValidationException e) {
        return e.getErrors().getFirst().field();
    }

    @Test
    @DisplayName("add inserts at the position, gives the stage a code from its name, and renumbers the stages after it")
    void addStage() {
        var created = service.applyCommand(PORTAL, add(" Due diligence ", 2));

        assertThat(created.getStepNo()).isEqualTo(2);
        assertThat(created.getCode()).isEqualTo("DUE_DILIGENCE");
        assertThat(created.getName()).isEqualTo("Due diligence");
        assertThat(codesInOrder()).containsExactly("APPLICATION", "DUE_DILIGENCE", "ASSESSMENT", "AWARD");
        assertNumberedOneToN();
        assertThat(movedAside).containsExactlyInAnyOrder(32, 33);
        assertThat(changedBeforeMoveAside).isFalse();
    }

    @Test
    @DisplayName("add at the end moves nothing aside; a code a removed stage used gets a suffix")
    void addAtEnd() {
        when(stageRepository.existsByPipelineIdAndCode(PORTAL, "REVIEW")).thenReturn(true);

        var created = service.applyCommand(PORTAL, add("Review", 4));

        assertThat(created.getCode()).isEqualTo("REVIEW_2");
        assertThat(created.getStepNo()).isEqualTo(4);
        assertThat(movedAside).isEmpty();
    }

    @Test
    @DisplayName("add refuses a position outside 1 to n+1, a name already used (ignoring case) and fields add doesn't use")
    void addRules() {
        assertThatThrownBy(() -> service.applyCommand(PORTAL, add("Review", 0)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(fieldOf(e)).isEqualTo("position"));
        assertThatThrownBy(() -> service.applyCommand(PORTAL, add("Review", 5)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().message()).isEqualTo("Choose a position from 1 to 4."));
        assertThatThrownBy(() -> service.applyCommand(PORTAL, add("assessment", 1)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
        assertThatThrownBy(() -> service.applyCommand(PORTAL, add("Review", null)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(fieldOf(e)).isEqualTo("position"));
        assertThatThrownBy(() -> service.applyCommand(PORTAL, new StageCommandDto(StageAction.ADD, "Review", 1, 31, null)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(fieldOf(e)).isEqualTo("stageId"));
        verify(stageRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("rename changes only the name: the code and the numbering stay")
    void renameStage() {
        var renamed = service.applyCommand(PORTAL, rename(32, "Capacity assessment"));

        assertThat(renamed.getName()).isEqualTo("Capacity assessment");
        assertThat(renamed.getCode()).isEqualTo("ASSESSMENT");
        assertThat(renamed.getStepNo()).isEqualTo(2);
        verify(stageRepository, never()).moveAside(anyCollection());
    }

    @Test
    @DisplayName("rename may change a name's case, but not take another stage's name; a stage of another pipeline → 422")
    void renameRules() {
        assertThat(service.applyCommand(PORTAL, rename(32, "ASSESSMENT")).getName()).isEqualTo("ASSESSMENT");
        assertThatThrownBy(() -> service.applyCommand(PORTAL, rename(32, "award")))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
        assertThatThrownBy(() -> service.applyCommand(PORTAL, rename(46, "Elsewhere")))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(fieldOf(e)).isEqualTo("stageId"));
    }

    @Test
    @DisplayName("move swaps a stage with its neighbour and renumbers both; past either end → 422")
    void moveStage() {
        service.applyCommand(PORTAL, move(32, StageDirection.DOWN));

        assertThat(codesInOrder()).containsExactly("APPLICATION", "AWARD", "ASSESSMENT");
        assertNumberedOneToN();
        assertThat(movedAside).containsExactlyInAnyOrder(32, 33);

        assertThatThrownBy(() -> service.applyCommand(PORTAL, move(31, StageDirection.UP)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().message()).isEqualTo("The stage is already first."));
        assertThatThrownBy(() -> service.applyCommand(PORTAL, move(32, StageDirection.DOWN)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().message()).isEqualTo("The stage is already last."));
    }

    @Test
    @DisplayName("remove soft-deletes the stage, makes it inactive, parks it at minus its id and renumbers the rest")
    void removeStage() {
        var removed = service.applyCommand(PORTAL, remove(31));

        assertThat(removed.isDeleted()).isTrue();
        assertThat(removed.getStatus()).isEqualTo(RecordStatus.INACTIVE.name());
        assertThat(removed.getStepNo()).isEqualTo(-31);
        assertThat(codesInOrder()).containsExactly("ASSESSMENT", "AWARD");
        assertNumberedOneToN();
        assertThat(movedAside).containsExactlyInAnyOrder(31, 32, 33);
        assertThat(changedBeforeMoveAside).isFalse();
    }

    @Test
    @DisplayName("a field pipeline's stages can't be removed; the last stage of any pipeline can't be removed")
    void removeRules() {
        assertThatThrownBy(() -> service.applyCommand(FIELD, remove(46)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(fieldOf(e)).isEqualTo("action"));

        List<StageDefinition> single = stages(PORTAL, 31, "APPLICATION");
        when(stageRepository.findByPipelineIdAndDeletedFalseOrderByStepNo(PORTAL)).thenReturn(single);
        assertThatThrownBy(() -> service.applyCommand(PORTAL, remove(31)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().message()).isEqualTo("A pipeline keeps at least one stage."));
        verify(stageRepository, never()).moveAside(anyCollection());
    }

    @Test
    @DisplayName("a field pipeline still takes add, rename and move, and no command changes an existing code")
    void fieldPipelineEdits() {
        service.applyCommand(FIELD, add("Follow-up", 2));
        service.applyCommand(FIELD, rename(46, "First contact"));
        service.applyCommand(FIELD, move(47, StageDirection.UP));

        assertThat(codesInOrder()).containsExactly("CLOSURE", "INTAKE");
        assertThat(fieldStages).extracting(StageDefinition::getCode).containsExactly("INTAKE", "CLOSURE");
        assertThat(fieldStages.getFirst().getName()).isEqualTo("First contact");
    }

    @Test
    @DisplayName("an inactive or missing pipeline → 404")
    void access() {
        PipelineDefinition retired = pipeline(7, 2, 1);
        retired.setStatus(RecordStatus.INACTIVE.name());
        when(pipelineRepository.findById(7)).thenReturn(Optional.of(retired));
        assertThatThrownBy(() -> service.applyCommand(7, add("Review", 1))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.applyCommand(99, add("Review", 1))).isInstanceOf(NotFoundException.class);

    }
}
