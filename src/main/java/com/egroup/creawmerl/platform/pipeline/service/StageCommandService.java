package com.egroup.creawmerl.platform.pipeline.service;

import com.egroup.creawmerl.platform.pipeline.dto.StageCommandDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageDefinitionResponseDto;
import com.egroup.creawmerl.platform.pipeline.mapper.StageDefinitionMapper;
import com.egroup.creawmerl.platform.pipeline.model.PipelineDefinition;
import com.egroup.creawmerl.platform.pipeline.model.StageDefinition;
import com.egroup.creawmerl.platform.pipeline.model.StageDirection;
import com.egroup.creawmerl.platform.pipeline.repository.PipelineDefinitionRepository;
import com.egroup.creawmerl.platform.pipeline.repository.StageDefinitionRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static com.egroup.creawmerl.platform.pipeline.service.StageNames.requireName;
import static com.egroup.creawmerl.shared.lookup.LookupRules.generateCode;

/**
 * The stage commands of PATCH {@code /admin/pipelines/:id?operation=stage} (portal contract,
 * Pipelines): add, rename, move and remove. Each is one transaction that leaves the live stages
 * numbered 1 to n.
 *
 * <ul>
 *     <li>Names are unique in the pipeline, ignoring case. A new stage's code comes from its name,
 *     unique in the pipeline (removed stages included), and no command changes a code: the field
 *     app stores them.</li>
 *     <li>A field pipeline (version 2 and up) keeps all its stages: {@code remove} is refused until
 *     the enrolment module can tell whether a stage is in use.</li>
 *     <li>A removed stage is soft-deleted, made inactive and parked at minus its id.</li>
 *     <li>The command changes no stage until the stages it renumbers have been moved aside, so each
 *     changed stage gets one audit row with its real before and after.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StageCommandService {

    private final PipelineDefinitionRepository pipelineRepository;
    private final StageDefinitionRepository stageRepository;
    private final PermissionEvaluator permissionEvaluator;
    private final StageDefinitionMapper stageMapper;

    /**
     * Applies the command and returns the stage it acted on (the new one for {@code add}). Needs
     * global {@code UPDATE}; 404 when the pipeline isn't active, 422 on a bad command.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public StageDefinitionResponseDto applyCommand(final int pipelineId, final StageCommandDto command) {
        PipelineDefinition pipeline = pipelineRepository.findById(pipelineId).filter(PipelineDefinition::isActive)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        List<StageDefinition> stages = new ArrayList<>(stageRepository.findByPipelineIdAndDeletedFalseOrderByStepNo(pipelineId));

        StageDefinition stage = switch (command.action()) {
            case ADD -> addStage(pipeline, stages, command);
            case RENAME -> renameStage(stages, command);
            case MOVE -> moveStage(stages, command);
            case REMOVE -> removeStage(pipeline, stages, command);
        };
        log.info("[PIPELINE][StageCommand] stage command applied: pipelineId={}, action={}, stageId={}, stageCode={}, stepNo={}", pipelineId, command.action(), stage.getId(), stage.getCode(), stage.getStepNo());
        return stageMapper.toDto(stage);
    }

    /** Inserts a new stage at {@code position} (1 to n + 1) and pushes the later ones down. */
    private StageDefinition addStage(final PipelineDefinition pipeline, final List<StageDefinition> stages, final StageCommandDto command) {
        refuseUnused(command.stageId(), "stageId", command);
        refuseUnused(command.direction(), "direction", command);
        String name = requireUniqueName(stages, command.name(), null);
        int position = require(command.position(), "position");
        if (position < 1 || position > stages.size() + 1) {
            throw ValidationException.field("position", "Choose a position from 1 to %d.".formatted(stages.size() + 1));
        }

        StageDefinition stage = new StageDefinition();
        stage.setPipelineId(pipeline.getId());
        stage.setName(name);
        stage.setCode(generateCode(name, code -> stageRepository.existsByPipelineIdAndCode(pipeline.getId(), code)));
        stages.add(position - 1, stage);
        renumber(stages, null);
        return stage;
    }

    private StageDefinition renameStage(final List<StageDefinition> stages, final StageCommandDto command) {
        refuseUnused(command.position(), "position", command);
        refuseUnused(command.direction(), "direction", command);
        StageDefinition stage = findStage(stages, command);
        stage.setName(requireUniqueName(stages, command.name(), stage));
        return stageRepository.save(stage);
    }

    /** Swaps the stage with its neighbour; 422 at either end. */
    private StageDefinition moveStage(final List<StageDefinition> stages, final StageCommandDto command) {
        refuseUnused(command.name(), "name", command);
        refuseUnused(command.position(), "position", command);
        StageDefinition stage = findStage(stages, command);
        StageDirection direction = require(command.direction(), "direction");
        int from = stages.indexOf(stage);
        int to = direction == StageDirection.UP ? from - 1 : from + 1;
        if (to < 0 || to >= stages.size()) {
            throw ValidationException.field("direction", direction == StageDirection.UP ? "The stage is already first." : "The stage is already last.");
        }
        stages.add(to, stages.remove(from));
        renumber(stages, null);
        return stage;
    }

    /** Refused on a field pipeline and on its last stage. */
    private StageDefinition removeStage(final PipelineDefinition pipeline, final List<StageDefinition> stages, final StageCommandDto command) {
        refuseUnused(command.name(), "name", command);
        refuseUnused(command.position(), "position", command);
        refuseUnused(command.direction(), "direction", command);
        if (pipeline.getVersion() >= PipelineService.FIRST_FIELD_VERSION) {
            throw ValidationException.field("action", "A field pipeline's stages can't be removed: the field app relies on them.");
        }
        StageDefinition stage = findStage(stages, command);
        if (stages.size() == 1) {
            throw ValidationException.field("stageId", "A pipeline keeps at least one stage.");
        }
        stages.remove(stage);
        renumber(stages, stage);
        return stage;
    }

    /**
     * Numbers {@code stages} 1 to n and parks {@code removed}, if any, at minus its id. The stages
     * whose number changes are first moved aside in one bulk update, which the unique
     * {@code (pipeline_id, step_no)} needs and which isn't audited; their own updates follow.
     */
    private void renumber(final List<StageDefinition> stages, final StageDefinition removed) {
        List<StageDefinition> changing = new ArrayList<>(IntStream.range(0, stages.size())
                .filter(i -> stages.get(i).getId() != null && stages.get(i).getStepNo() != i + 1)
                .mapToObj(stages::get)
                .toList());
        if (removed != null) changing.add(removed);
        if (!changing.isEmpty()) {
            stageRepository.moveAside(changing.stream().map(StageDefinition::getId).toList());
        }

        for (int i = 0; i < stages.size(); i++) {
            stages.get(i).setStepNo(i + 1);
        }
        if (removed != null) {
            removed.setDeleted(true);
            removed.setStatus(RecordStatus.INACTIVE.name());
            removed.setStepNo(-removed.getId());
        }
        stageRepository.saveAll(stages);
        if (removed != null) stageRepository.save(removed);
    }

    /** The trimmed name; 422 when it is out of range or another live stage has it, ignoring case. */
    private static String requireUniqueName(final List<StageDefinition> stages, final String name, final StageDefinition self) {
        String trimmed = requireName("name", name);
        if (stages.stream().anyMatch(stage -> stage != self && stage.getName().equalsIgnoreCase(trimmed))) {
            throw ValidationException.duplicate("name", "A stage with this name is already in the pipeline.");
        }
        return trimmed;
    }

    private static StageDefinition findStage(final List<StageDefinition> stages, final StageCommandDto command) {
        int stageId = require(command.stageId(), "stageId");
        return stages.stream().filter(stage -> stage.getId() == stageId).findFirst()
                .orElseThrow(() -> ValidationException.field("stageId", "Choose a stage of this pipeline."));
    }

    private static <T> T require(final T value, final String field) {
        if (value == null) throw ValidationException.field(field, UserMessages.REQUIRED);
        return value;
    }

    /** 422 when the command sends a field its action doesn't use, as the contract lists exact bodies. */
    private static void refuseUnused(final Object value, final String field, final StageCommandDto command) {
        if (value != null) {
            throw ValidationException.field(field, "Not used by %s.".formatted(command.action()));
        }
    }
}
