package com.stride.identity.platform.accesscontrol;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.ActiveStatus;
import jakarta.persistence.Column;
import org.hibernate.annotations.SQLJoinTableRestriction;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.Set;
import java.util.stream.Collectors;

/** `identity.sql`'s `role` table, joined to {@link Permission} through `role_permission`. */
@Entity
@Table(name = "role")
@Getter
@Setter
@NoArgsConstructor
public class Role extends StatusEntity<ActiveStatus> {
    @Column(name = "code", nullable = false)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "is_deleted")
    private boolean deleted;

    @ManyToMany(fetch = FetchType.EAGER)
    @SQLJoinTableRestriction("is_deleted = 0")
    @JoinTable(name = "role_permission", joinColumns = @JoinColumn(name = "role_id"), inverseJoinColumns = @JoinColumn(name = "permission_id"))
    private Set<Permission> permissions;

    /** The codes of every permission this role grants, e.g. {@code backoffice.merchant.view}. */
    public Set<String> permissionCodes() {
        return permissions.stream().map(Permission::getCode).collect(Collectors.toUnmodifiableSet());
    }
}
