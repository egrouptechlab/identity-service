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
 * A ward: the {@code ward} table, the location every participant and organisation points to.
 * Its sub-county is fixed after create.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "ward")
@Getter
@Setter
public class Ward extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "ward";

    @Column(name = "sub_county_id", updatable = false)
    private Integer subCountyId;

    @Column(name = "name")
    private String name;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
