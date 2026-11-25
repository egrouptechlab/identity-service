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
 * A role assignment: the {@code user_role} table. The role's permissions are held for
 * {@code pillarId}, or for all pillars when it is null.
 *
 * <p>The schema's unique key is {@code (user_id, role_id, pillar_scope)}, where the generated
 * column {@code pillar_scope = COALESCE(pillar_id, 0)} makes duplicate all-pillar assignments
 * clash. It is not mapped here; the service checks for duplicates first and turns a clash into a
 * 422. Assignments are deactivated, never deleted.</p>
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "user_role")
@Getter
@Setter
public class UserRole extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "user_role";

    @Column(name = "user_id", updatable = false)
    private Integer userId;

    @Column(name = "role_id", updatable = false)
    private Integer roleId;

    @Column(name = "pillar_id", updatable = false)
    private Integer pillarId;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
