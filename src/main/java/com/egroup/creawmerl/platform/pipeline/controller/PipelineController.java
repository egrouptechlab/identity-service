package com.egroup.creawmerl.platform.pipeline.controller;

import com.egroup.creawmerl.platform.pipeline.dto.CreatePipelineDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageCommandDto;
import com.egroup.creawmerl.platform.pipeline.model.StageAction;
import com.egroup.creawmerl.platform.pipeline.service.PipelineQueryService;
import com.egroup.creawmerl.platform.pipeline.service.PipelineSetupService;
import com.egroup.creawmerl.platform.pipeline.service.StageCommandService;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;

/**
 * Configures each pillar's pipelines: the ordered stages a participant or organisation moves
 * through. Every route is checked by the route permissions; pillar identifiers select domain data.
 *
 * <p>Served at {@code /admin/pipelines}, with the stages as {@code /admin/pipelines/:id/stages}
 * (portal contract, Pipelines).
 */
@RestController
@RequestMapping("/admin/pipelines")
@RequiredArgsConstructor
public class PipelineController {

    private final PipelineQueryService pipelineQueryService;
    private final PipelineSetupService pipelineSetupService;
    private final StageCommandService stageCommandService;

    /** The pipelines of the pillars the caller configures; {@code include=stages} adds each one's stages. */
    @GetMapping
    public ResponseEntity<ResponseDto> listPipelines(@Valid @ModelAttribute final FiltersDto filters,
                                                     @RequestParam(required = false) final String include) {
        boolean includeStages = include != null && Arrays.asList(include.split(",")).contains("stages");
        return ResponseUtils.ok(pipelineQueryService.listPipelines(filters, includeStages));
    }

    @GetMapping("/pillars")
    public ResponseEntity<ResponseDto> listConfigurablePillars() {
        return ResponseUtils.ok(pipelineQueryService.listConfigurablePillars());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getPipeline(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(pipelineQueryService.getPipeline(id));
    }

    @GetMapping("/{id}/stages")
    public ResponseEntity<ResponseDto> listStages(@PathVariable @Positive final int id, @Valid @ModelAttribute final FiltersDto filters) {
        return ResponseUtils.ok(pipelineQueryService.listStages(id, filters));
    }

    /** Creates a pillar's first pipeline with its first and last stages. */
    @PostMapping
    public ResponseEntity<ResponseDto> createPipeline(@Valid @RequestBody final CreatePipelineDto body) {
        return ResponseUtils.created(pipelineSetupService.createPipeline(body));
    }

    /** A stage command: {@code add} answers 201 with the new stage, the others 200 with the stage acted on. */
    @PatchMapping(path = "/{id}", params = "operation=stage")
    public ResponseEntity<ResponseDto> applyStageCommand(@PathVariable @Positive final int id, @Valid @RequestBody final StageCommandDto body) {
        var stage = stageCommandService.applyCommand(id, body);
        return body.action() == StageAction.ADD ? ResponseUtils.created(stage) : ResponseUtils.ok(stage);
    }

    /** Always 422: pipelines and stages change only through the stage commands (portal contract, Pipelines). */
    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> refusePlainUpdate(@PathVariable @Positive final int id) {
        throw new ValidationException("Use pipeline configuration commands.", null);
    }
}
