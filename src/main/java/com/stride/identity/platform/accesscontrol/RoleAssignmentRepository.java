package com.stride.identity.platform.accesscontrol;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Loads and persists role assignments for users and API clients. Every finder returns only active
 * assignments: both the assignment and its role are {@code ACTIVE} and not deleted, so a suspended
 * or deleted one never grants access.
 */
public interface RoleAssignmentRepository extends JpaRepository<RoleAssignment, Long> {

    String ACTIVE = "com.stride.identity.platform.reference.ActiveStatus.ACTIVE";
    String IS_ACTIVE = " and ra.deleted = false and ra.status = " + ACTIVE + " and ra.role.deleted = false and ra.role.status = " + ACTIVE;

    /** Every active assignment of a user, global and merchant-scoped. */
    @EntityGraph(attributePaths = {"role", "role.permissions"})
    @Query("select ra from RoleAssignment ra where ra.userAccountId = :userAccountId" + IS_ACTIVE)
    List<RoleAssignment> findActiveByUserAccountId(Long userAccountId);

    /** Active assignments for one API client at one merchant. */
    @EntityGraph(attributePaths = {"role", "role.permissions"})
    @Query("select ra from RoleAssignment ra where ra.apiClientId = :apiClientId and ra.organisationId = :organisationId" + IS_ACTIVE)
    List<RoleAssignment> findActiveByApiClientIdAndOrganisationId(Long apiClientId, Long organisationId);

    /** Active assignments for one user at one merchant. */
    @EntityGraph(attributePaths = {"role", "role.permissions"})
    @Query("select ra from RoleAssignment ra where ra.userAccountId = :userAccountId and ra.organisationId = :organisationId" + IS_ACTIVE)
    List<RoleAssignment> findActiveByUserAccountIdAndOrganisationId(Long userAccountId, Long organisationId);

    /** Active global (not merchant-scoped) roles for one page of back-office users. */
    @Query("select ra from RoleAssignment ra where ra.userAccountId in :userAccountIds and ra.organisationId is null" + IS_ACTIVE)
    List<RoleAssignment> findActiveGlobalByUserAccountIdIn(Collection<Long> userAccountIds);

    /** Active roles of one page of a merchant's API clients. */
    @Query("select ra from RoleAssignment ra where ra.apiClientId in :apiClientIds and ra.organisationId = :organisationId" + IS_ACTIVE)
    List<RoleAssignment> findActiveByApiClientIdInAndOrganisationId(Collection<Long> apiClientIds, Long organisationId);

    /**
     * Every active user assignment, global or merchant-scoped, whose role currently grants
     * {@code permissionCode} through a {@code role_permission} row that isn't soft-deleted. Whether
     * the assignment actually applies (its scope, its account, its channel) is left to
     * {@link ActiveRoleAssignments#existsActiveHumanHolder(String)}, so those rules stay in one place.
     */
    @Query("select ra from RoleAssignment ra where ra.userAccountId is not null" + IS_ACTIVE
            + " and exists (select 1 from RolePermission rp, Permission p"
            + " where rp.roleId = ra.role.id and rp.deleted = false and p.id = rp.permissionId and p.code = :permissionCode)")
    List<RoleAssignment> findActiveUserAssignmentsGranting(@Param("permissionCode") String permissionCode);

    /** Active roles at one merchant for one page of its users. */
    @Query("select ra from RoleAssignment ra where ra.userAccountId in :userAccountIds and ra.organisationId = :organisationId" + IS_ACTIVE)
    List<RoleAssignment> findActiveByUserAccountIdInAndOrganisationId(Collection<Long> userAccountIds, Long organisationId);
}
