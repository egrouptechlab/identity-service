package com.egroup.creawmerl.platform.usermanagement.repository;

import com.egroup.creawmerl.platform.usermanagement.dto.GrantRow;
import com.egroup.creawmerl.platform.usermanagement.dto.RoleAssignmentRow;
import com.egroup.creawmerl.platform.usermanagement.dto.UserRoleFiltersDto;
import com.egroup.creawmerl.platform.usermanagement.model.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Queries on the {@code user_role} table, including the joins that resolve what a user or a role
 * grants. Every grant query counts only active, non-deleted links.
 */
public interface UserRoleRepository extends JpaRepository<UserRole, Integer> {

    @Query("""
            select (count(ur) > 0) from UserRole ur, Role r, User u
            where ur.userId = :userId and u.id = ur.userId and r.id = ur.roleId
              and r.code = 'SYSTEM_SUPER_ADMIN' and r.systemRole = true and ur.pillarId is null
              and u.deleted = false and u.status = 'ACTIVE'
              and ur.deleted = false and ur.status = 'ACTIVE'
              and r.deleted = false and r.status = 'ACTIVE'
            """)
    boolean isSystemSuperAdministrator(@Param("userId") Integer userId);

    /** A user's effective permission codes, with each assignment's pillar, through active, non-deleted links. */
    String GRANT_ROWS = """
            select new com.egroup.creawmerl.platform.usermanagement.dto.GrantRow(p.code, ur.pillarId, r.id, rp.id)
            from UserRole ur, Role r, RolePermission rp, Permission p, User u
            where ur.userId = :userId and u.id = ur.userId
              and r.id = ur.roleId and rp.roleId = r.id and p.id = rp.permissionId
              and ur.deleted = false and ur.status = 'ACTIVE'
              and r.deleted = false and r.status = 'ACTIVE'
              and rp.deleted = false and rp.status = 'ACTIVE'
              and p.deleted = false and p.status = 'ACTIVE'
            """;

    String ACTIVE_USER = " and u.deleted = false and u.status = 'ACTIVE'";

    /** Assignments by optional user, role, pillar and status; retired ones only when asked for. */
    @Query("""
            select ur from UserRole ur
            where (:#{#filters.includeDeleted} = true or ur.deleted = false)
              and (:#{#filters.userId} is null or ur.userId = :#{#filters.userId})
              and (:#{#filters.roleId} is null or ur.roleId = :#{#filters.roleId})
              and (:#{#filters.pillarId} is null or ur.pillarId = :#{#filters.pillarId})
              and (:#{#filters.status} is null or ur.status = :#{#filters.status})
            """)
    Page<UserRole> findWithFilters(@Param("filters") UserRoleFiltersDto filters, Pageable pageable);

    List<UserRole> findByUserIdInAndDeletedFalse(Collection<Integer> userIds);

    /** The assignment for this user, role and scope, retired or not; {@code pillarId == null} is the all-pillar scope. */
    @Query("""
            select ur from UserRole ur
            where ur.userId = :userId and ur.roleId = :roleId
              and ((:pillarId is null and ur.pillarId is null) or ur.pillarId = :pillarId)
            """)
    Optional<UserRole> findAssignment(@Param("userId") Integer userId, @Param("roleId") Integer roleId, @Param("pillarId") Integer pillarId);

    /** The grants an active user holds; none when the user is inactive or deleted. */
    @Query(GRANT_ROWS + ACTIVE_USER)
    List<GrantRow> findGrantRowsOfActiveUser(@Param("userId") Integer userId);

    /** The grants the user would hold if active: checked before reactivating an account. */
    @Query(GRANT_ROWS)
    List<GrantRow> findGrantRowsIgnoringUserStatus(@Param("userId") Integer userId);

    /** Users who hold the role through an active assignment: whoever disabling the role affects. */
    @Query("select distinct ur.userId from UserRole ur where ur.roleId = :roleId and ur.deleted = false and ur.status = 'ACTIVE'")
    List<Integer> findActiveHolderIds(@Param("roleId") Integer roleId);

    /** Codes of the active permissions on a role's active grants: what assigning the role hands out. */
    @Query("""
            select p.code from RolePermission rp, Permission p
            where rp.roleId = :roleId and p.id = rp.permissionId
              and rp.deleted = false and rp.status = 'ACTIVE'
              and p.deleted = false and p.status = 'ACTIVE'
            """)
    List<String> findActivePermissionCodes(@Param("roleId") Integer roleId);

    /** Names of an active user's active roles on active assignments, with each assignment's pillar. */
    @Query("""
            select new com.egroup.creawmerl.platform.usermanagement.dto.RoleAssignmentRow(r.name, ur.pillarId)
            from UserRole ur, Role r, User u
            where ur.userId = :userId and r.id = ur.roleId and u.id = ur.userId
              and ur.deleted = false and ur.status = 'ACTIVE'
              and r.deleted = false and r.status = 'ACTIVE'
            """ + ACTIVE_USER)
    List<RoleAssignmentRow> findActiveRoleAssignments(@Param("userId") Integer userId);
}
