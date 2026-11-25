package com.egroup.creawmerl.platform.programmes.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A topic within an activity type: the {@code activity_topic} table. Its activity type is fixed
 * after create.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "activity_topic")
@Getter
@Setter
public class ActivityTopic extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "activity_topic";

    @Column(name = "activity_type_id", updatable = false)
    private Integer activityTypeId;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    /** Position in the curriculum, from 1. */
    @Column(name = "sequence_no")
    private int sequenceNo;

    /** Stable code the field app stores; generated from the name on create and never changed. */
    @Column(name = "code", updatable = false)
    private String code;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
