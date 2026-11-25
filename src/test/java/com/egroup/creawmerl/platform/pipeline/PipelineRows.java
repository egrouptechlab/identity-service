package com.egroup.creawmerl.platform.pipeline;

import com.egroup.creawmerl.platform.pipeline.model.PipelineDefinition;
import com.egroup.creawmerl.platform.pipeline.model.StageDefinition;

import java.util.ArrayList;
import java.util.List;

/** Pipeline and stage rows as repositories would return them, for service tests. */
public final class PipelineRows {

    private PipelineRows() {
    }

    public static PipelineDefinition pipeline(final int id, final int pillarId, final int version) {
        PipelineDefinition pipeline = new PipelineDefinition();
        pipeline.setId(id);
        pipeline.setPillarId(pillarId);
        pipeline.setName("Pipeline " + id);
        pipeline.setVersion(version);
        return pipeline;
    }

    public static StageDefinition stage(final int id, final int pipelineId, final int stepNo, final String code) {
        StageDefinition stage = new StageDefinition();
        stage.setId(id);
        stage.setPipelineId(pipelineId);
        stage.setStepNo(stepNo);
        stage.setCode(code);
        stage.setName(code.charAt(0) + code.substring(1).toLowerCase().replace('_', ' '));
        return stage;
    }

    /** Stages {@code firstId}, {@code firstId + 1}… at steps 1, 2… with these codes, as a mutable list. */
    public static List<StageDefinition> stages(final int pipelineId, final int firstId, final String... codes) {
        List<StageDefinition> stages = new ArrayList<>();
        for (int i = 0; i < codes.length; i++) {
            stages.add(stage(firstId + i, pipelineId, i + 1, codes[i]));
        }
        return stages;
    }
}
