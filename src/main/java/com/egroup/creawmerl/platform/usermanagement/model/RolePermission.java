package com.egroup.creawmerl.platform.usermanagement.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/** A permission granted to a role: the {@code role_permission} table. Deactivated, never deleted. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "role_permission",
        uniqueConstraints = @UniqueConstraint(name = "ux_role_permission_role_id_permission_id", columnNames = {"role_id", "permission_id"}))
@Getter
@Setter
public class RolePermission extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "role_permission";

    @Column(name = "role_id", updatable = false)
    private Integer roleId;

    @Column(name = "permission_id", updatable = false)
    private Integer permissionId;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
