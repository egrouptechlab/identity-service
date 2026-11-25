package com.egroup.creawmerl.platform.pipeline.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A stage of a pipeline: the {@code stage_definition} table. {@code step_no} runs 1 to n over the
 * live stages; a removed stage keeps minus its id, so it never takes a live number again.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "stage_definition")
@Getter
@Setter
public class StageDefinition extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "stage_definition";

    @Column(name = "pipeline_id", updatable = false)
    private Integer pipelineId;

    @Column(name = "step_no")
    private int stepNo;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "trigger_description")
    private String triggerDescription;

    @Column(name = "key_activities")
    private String keyActivities;

    @Column(name = "documents_needed")
    private String documentsNeeded;

    @Column(name = "system_tool")
    private String systemTool;

    @Column(name = "typical_duration")
    private String typicalDuration;

    @Column(name = "completion_criteria")
    private String completionCriteria;

    /** The pillar this stage hands a participant on to, if any. */
    @Column(name = "leads_to_pillar_id")
    private Integer leadsToPillarId;

    /** Stable code the API uses ({@code SUPPORT_PLAN}): generated from the name on create and never changed. */
    @Column(name = "code", updatable = false)
    private String code;

    /** May be skipped as not needed. */
    @Column(name = "is_optional")
    private boolean optional;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
