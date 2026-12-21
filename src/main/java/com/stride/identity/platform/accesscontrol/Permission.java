package com.stride.identity.platform.accesscontrol;

import com.stride.identity.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

/**
 * `identity.sql`'s `permission` table, e.g. {@code psp.merchant.view}. A deleted or non-ACTIVE
 * permission is filtered out at the SQL level, so no role can grant it.
 */
@Entity
@Table(name = "permission")
@SQLRestriction("is_deleted = 0 and status = 'ACTIVE'")
@Getter
@NoArgsConstructor
public class Permission extends BaseEntity {

    @Column(name = "code", nullable = false)
    private String code;
}
