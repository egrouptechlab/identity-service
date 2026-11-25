package com.egroup.creawmerl.platform.projects.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A funder of projects: the {@code donor} table. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "donor")
@Getter
@Setter
public class Donor extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "donor";

    @Column(name = "name")
    private String name;

    @Column(name = "notes")
    private String notes;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
