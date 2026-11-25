package com.egroup.creawmerl.platform.location.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A county: the {@code county} table. Names are unique ignoring case.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "county")
@Getter
@Setter
public class County extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "county";

    @Column(name = "name")
    private String name;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
