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
 * A pillar's pipeline of stages: the {@code pipeline_definition} table. The pillar's newest
 * active version is the one in use; the field app's pipelines are version 2.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "pipeline_definition")
@Getter
@Setter
public class PipelineDefinition extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "pipeline_definition";

    @Column(name = "pillar_id", updatable = false)
    private Integer pillarId;

    @Column(name = "name")
    private String name;

    @Column(name = "version", updatable = false)
    private int version;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
