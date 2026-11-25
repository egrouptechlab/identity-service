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
 * A named bundle of permissions: the {@code role} table. {@code code} is immutable and unique
 * ignoring case. Only a system super administrator can manage other system bundles;
 * the super-administrator bundle itself remains API-locked.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "role")
@Getter
@Setter
public class Role extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "role";

    @Column(name = "code", updatable = false)
    private String code;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "is_system_role")
    private boolean systemRole;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
