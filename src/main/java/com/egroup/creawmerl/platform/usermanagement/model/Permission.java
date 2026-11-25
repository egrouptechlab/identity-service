package com.egroup.creawmerl.platform.usermanagement.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A permission code such as {@code READ}: the {@code permission} table. {@code code}
 * and {@code module} are immutable; {@code code} is unique ignoring case.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "permission")
@Getter
@Setter
public class Permission extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "permission";

    @Column(name = "code", updatable = false)
    private String code;

    @Column(name = "module", updatable = false)
    private String module;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
