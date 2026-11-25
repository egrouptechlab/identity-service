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
 * A sub-county: the {@code sub_county} table. Its county is fixed after create.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "sub_county")
@Getter
@Setter
public class SubCounty extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "sub_county";

    @Column(name = "county_id", updatable = false)
    private Integer countyId;

    @Column(name = "name")
    private String name;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
