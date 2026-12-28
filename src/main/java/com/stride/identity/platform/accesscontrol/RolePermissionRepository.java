package com.stride.identity.platform.accesscontrol;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Loads and persists {@code role_permission} grant rows directly, independent of {@link Role}'s
 * {@code permissions} collection.
 */
public interface RolePermissionRepository extends JpaRepository<RolePermission, Long> {

    /**
     * A role's grant row for a permission, soft-deleted or not, so the caller can tell "never
     * granted" apart from "revoked, can be un-deleted".
     */
    Optional<RolePermission> findByRoleIdAndPermissionId(Long roleId, Long permissionId);

    /**
     * {@code true} iff some account that {@link com.stride.identity.platform.account.UserAccount#canSignIn()}
     * holds {@code permissionCode}: it has an active {@link RoleAssignment} (see
     * {@link RoleAssignmentRepository#IS_ACTIVE}) to an active {@link Role} whose {@code role_permission}
     * row for that permission is not soft-deleted. A suspended or deleted account, a soft-deleted
     * grant, or an inactive/deleted role never counts.
     */
    @Query("select case when count(ra) > 0 then true else false end "
            + "from RoleAssignment ra, UserAccount ua "
            + "where ua.id = ra.userAccountId "
            + "and ua.status = com.stride.identity.platform.reference.AccountStatus.ACTIVE"
            + RoleAssignmentRepository.IS_ACTIVE
            + " and exists (select 1 from RolePermission rp, Permission p "
            + "where rp.roleId = ra.role.id and rp.deleted = false and p.id = rp.permissionId and p.code = :permissionCode)")
    boolean existsActiveHumanHolder(@Param("permissionCode") String permissionCode);
}
