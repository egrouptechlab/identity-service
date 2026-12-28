package com.stride.identity.platform.accesscontrol;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repository for the permission catalogue (`identity.sql`'s {@code permission} table).
 * {@link Permission}'s {@code @SQLRestriction} already filters a deleted or non-ACTIVE row out at
 * the SQL level, so a lookup by code that finds nothing already means "unknown or inactive".
 */
public interface PermissionRepository extends JpaRepository<Permission, Long> {

    Optional<Permission> findByCode(String code);
}
