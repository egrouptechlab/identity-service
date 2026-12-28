package com.stride.identity.platform.accesscontrol;

import com.stride.identity.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One row of {@code role_permission}: role {@code roleId} grants permission {@code permissionId},
 * unless {@code deleted}. Mapped straight to the join table rather than through {@link Role}'s
 * {@code @ManyToMany permissions} collection, so a grant can be looked up and soft-deleted (or
 * revived) in place instead of only ever replacing the whole set.
 */
@Entity
@Table(name = "role_permission")
@Getter
@Setter
@NoArgsConstructor
public class RolePermission extends BaseEntity {
    @Column(name = "role_id", nullable = false)
    private Long roleId;

    @Column(name = "permission_id", nullable = false)
    private Long permissionId;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;
}
