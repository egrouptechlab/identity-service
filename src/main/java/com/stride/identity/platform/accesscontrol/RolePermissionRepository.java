package com.stride.identity.platform.accesscontrol;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Loads and persists {@code role_permission} grant rows directly, independent of {@link Role}'s
 * {@code permissions} collection. Who still holds a permission is answered by
 * {@link ActiveRoleAssignments#existsActiveHumanHolder(String)}, not here.
 */
public interface RolePermissionRepository extends JpaRepository<RolePermission, Long> {

    /**
     * A role's grant row for a permission, soft-deleted or not, so the caller can tell "never
     * granted" apart from "revoked, can be un-deleted".
     */
    Optional<RolePermission> findByRoleIdAndPermissionId(Long roleId, Long permissionId);
}
