package com.egroup.creawmerl.platform.usermanagement.service.access;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.RoleCodes;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The narrow delegation exception; it does not change domain or permission-bundle checks. */
@Service
@RequiredArgsConstructor
public class AccessAdministrationService {

    private final PermissionEvaluator permissionEvaluator;
    private final GrantResolver grantResolver;
    private final UserRoleRepository userRoleRepository;

    public boolean isSuperAdministrator() {
        return userRoleRepository.isSystemSuperAdministrator(CurrentUser.requireId());
    }

    public boolean isAccessAdministrator() {
        return permissionEvaluator.holdsAnywhere(PermissionCode.ACCESS_MANAGE);
    }

    public void requireManagedTarget(final int userId) {
        if (userId == CurrentUser.requireId()) {
            throw new ForbiddenException("You can't administer your own access.");
        }
        if (!isSuperAdministrator() && grantResolver.resolveAuthorityIgnoringStatus(userId).holds(PermissionCode.ACCESS_MANAGE.name())) {
            throw new ForbiddenException("Access administrators are managed through the controlled bootstrap procedure.");
        }
    }

    public boolean canDelegate(final Role role) {
        return role.isSystemRole() && RoleCodes.CANONICAL.contains(role.getCode())
                && !RoleCodes.SYSTEM_ADMIN.equals(role.getCode())
                && !userRoleRepository.findActivePermissionCodes(role.getId()).contains(PermissionCode.ACCESS_MANAGE.name());
    }
}
