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
 * A type of programme activity in a pillar (an SRHR health talk): the {@code activity_type} table,
 * which the API calls {@code activity_type_definition}. Its pillar is fixed after create.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "activity_type")
@Getter
@Setter
public class ActivityType extends BaseEntity {

    /** The API's name for the table, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "activity_type_definition";

    @Column(name = "pillar_id", updatable = false)
    private Integer pillarId;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    /** Stable code the field app stores; generated from the name on create and never changed. */
    @Column(name = "code", updatable = false)
    private String code;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
