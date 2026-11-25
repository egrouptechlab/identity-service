package com.egroup.creawmerl.platform.usermanagement;

import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import com.egroup.creawmerl.platform.usermanagement.model.Permission;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.RolePermission;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.UserRole;
import com.egroup.creawmerl.platform.usermanagement.service.access.Authority;

import java.util.Arrays;

/** Identity rows and grants as repositories and the resolver would return them, for service tests. */
public final class AccessRows {

    private AccessRows() {
    }

    public static User user(final int id, final String username) {
        User user = new User();
        user.setId(id);
        user.setFirstName("First " + username);
        user.setLastName("Last");
        user.setUsername(username);
        user.setEmail(username + "@creaw.org");
        user.setPhoneNumber("0711203344");
        user.setPasswordHash("password-hash");
        user.setStatus(RecordStatus.ACTIVE.name());
        return user;
    }

    public static Role role(final int id, final String code) {
        Role role = new Role();
        role.setId(id);
        role.setCode(code);
        role.setName(code.charAt(0) + code.substring(1).toLowerCase().replace('_', ' '));
        return role;
    }

    public static Permission permission(final int id, final String code) {
        Permission permission = new Permission();
        permission.setId(id);
        permission.setCode(code);
        permission.setModule("TEST");
        permission.setName("Permission " + code);
        return permission;
    }

    public static UserRole assignment(final int id, final int userId, final int roleId, final Integer pillarId) {
        UserRole assignment = new UserRole();
        assignment.setId(id);
        assignment.setUserId(userId);
        assignment.setRoleId(roleId);
        assignment.setPillarId(pillarId);
        return assignment;
    }

    public static RolePermission grant(final int id, final int roleId, final int permissionId) {
        RolePermission grant = new RolePermission();
        grant.setId(id);
        grant.setRoleId(roleId);
        grant.setPermissionId(permissionId);
        return grant;
    }

    /** Grants of {@code codes} for all pillars. */
    public static Authority globally(final String... codes) {
        return new Authority(Arrays.stream(codes).map(code -> new GrantResponseDto(code, null)).toList());
    }

    /** Grants of {@code codes} at one pillar. */
    public static Authority atPillar(final int pillarId, final String... codes) {
        return new Authority(Arrays.stream(codes).map(code -> new GrantResponseDto(code, pillarId)).toList());
    }
}
