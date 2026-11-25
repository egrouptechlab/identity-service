package com.egroup.creawmerl.platform.usermanagement.service.role;

import com.egroup.creawmerl.shared.security.PermissionArea;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateRolePermissionDto;
import com.egroup.creawmerl.platform.usermanagement.dto.RolePermissionResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateStatusDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.RolePermissionMapper;
import com.egroup.creawmerl.platform.usermanagement.model.Permission;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.RoleCodes;
import com.egroup.creawmerl.platform.usermanagement.model.RolePermission;
import com.egroup.creawmerl.platform.usermanagement.repository.PermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RolePermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RoleRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.Authority;
import com.egroup.creawmerl.platform.usermanagement.service.access.AccessAdministrationService;
import com.egroup.creawmerl.platform.usermanagement.service.access.GrantResolver;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * Role-permission grants (Task 01 §5.2). A grant can't touch a system role, can only give a
 * permission the caller holds, can't be removed while a holder of the role has more access than
 * the caller, and can't remove the caller's own user and permission management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RolePermissionService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateStatusDto NO_CHANGES = new UpdateStatusDto(null);

    private final RolePermissionRepository rolePermissionRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final PermissionEvaluator permissionEvaluator;
    private final GrantResolver grantResolver;
    private final AccessAdministrationService accessAdministrationService;
    private final RolePermissionMapper rolePermissionMapper;

    /**
     * Gives a role a permission.
     *
     * @throws ValidationException 422 for an unknown or inactive role or permission, or a grant that already exists
     *                             (switch the existing one back on instead)
     * @throws ForbiddenException  403 for a system role, or a permission the caller doesn't hold
     */
    @Auditable
    @Transactional
    public RolePermissionResponseDto grantPermission(final CreateRolePermissionDto dto) {
        Role role = roleRepository.findById(dto.roleId()).filter(candidate -> !candidate.isDeleted())
                .orElseThrow(() -> ValidationException.field("role_id", UserMessages.CHOOSE_ACTIVE_ROLE));
        requireEditableRole(role);
        if (!role.isActive()) {
            throw ValidationException.field("role_id", UserMessages.CHOOSE_ACTIVE_ROLE);
        }
        Permission permission = permissionRepository.findById(dto.permissionId()).filter(Permission::isActive)
                .orElseThrow(() -> ValidationException.field("permission_id", "Choose an active permission."));
        requireSupported(permission);
        if (rolePermissionRepository.findByRoleIdAndPermissionId(role.getId(), permission.getId()).isPresent()) {
            throw ValidationException.duplicate("permission_id", "This role already has this permission. Switch the existing grant back on instead.");
        }
        requireHoldsGlobally(permission.getCode());

        RolePermission grant = new RolePermission();
        grant.setRoleId(role.getId());
        grant.setPermissionId(permission.getId());
        rolePermissionRepository.saveAndFlush(grant);
        log.info("[ROLE_PERMISSION][Create] permission granted: grantId={}, roleId={}, permissionCode={}", grant.getId(), role.getId(), permission.getCode());

        return rolePermissionMapper.toDto(grant, role, permission);
    }

    /** Switches a grant on or off; 403 for a system role or when the caller's own access would be exceeded or lost. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public RolePermissionResponseDto updateGrant(final int grantId, final UpdateStatusDto dto) {
        return changeGrant(grantId, dto, null);
    }

    /** Soft-deletes the permission grant, with the same checks as switching it off (USER_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public RolePermissionResponseDto deleteGrant(final int grantId) {
        return changeGrant(grantId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted permission grant (USER_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public RolePermissionResponseDto restoreGrant(final int grantId) {
        return changeGrant(grantId, NO_CHANGES, false);
    }

    private RolePermissionResponseDto changeGrant(final int grantId, final UpdateStatusDto dto, final Boolean deleted) {
        RolePermission grant = rolePermissionRepository.findById(grantId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        Role role = roleRepository.findById(grant.getRoleId()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        requireEditableRole(role);
        Permission permission = permissionRepository.findById(grant.getPermissionId()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (PermissionCode.ACCESS_MANAGE.name().equals(permission.getCode()) && !accessAdministrationService.isSuperAdministrator()) {
            throw new ForbiddenException("Access administration is managed through the controlled bootstrap procedure.");
        }
        boolean wasActive = grant.isActive();
        // Before applying the change: the check reads the database, which Hibernate flushes first.
        boolean callerCoversHolders = permissionEvaluator.coversAccessOfAll(userRoleRepository.findActiveHolderIds(role.getId()));
        applyStatus(grant, dto.status(), null, deleted);

        if (wasActive && !grant.isActive()) requireCanRemove(grantId, callerCoversHolders);
        if (!wasActive && grant.isActive()) requireCanRestore(permission);

        rolePermissionRepository.saveAndFlush(grant);
        log.info("[ROLE_PERMISSION][Change] grant {}: grantId={}, roleId={}, permissionCode={}, status={}", describeChange(deleted), grantId, grant.getRoleId(), permission.getCode(), grant.getStatus());
        return rolePermissionMapper.toDto(grant, role, permission);
    }

    /** 403 unless the caller covers every holder's access and keeps their own user and permission management. */
    private void requireCanRemove(final int grantId, final boolean callerCoversHolders) {
        if (!callerCoversHolders) {
            throw new ForbiddenException("You can't remove a permission from a role held by someone with more access than your own.");
        }
        Authority authorityWithoutGrant = grantResolver.resolveAuthorityWithout(CurrentUser.requireId(), row -> row.rolePermissionId().equals(grantId));
        if (permissionEvaluator.getAuthority().coversAll(PermissionCode.namesIn(PermissionArea.USER))
                && !authorityWithoutGrant.coversAll(PermissionCode.namesIn(PermissionArea.USER))) {
            throw new ForbiddenException("You can't remove your last user and permission management access.");
        }
    }

    /** 422 for an inactive permission; 403 unless the caller holds it globally. */
    private void requireCanRestore(final Permission permission) {
        requireSupported(permission);
        if (!permission.isActive()) throw ValidationException.field("permission_id", "The permission is not active.");
        requireHoldsGlobally(permission.getCode());
    }

    /** A role may be assigned in any pillar, so a caller can only add a permission they hold for all pillars. */
    private void requireHoldsGlobally(final String code) {
        if (!permissionEvaluator.getAuthority().findPillarsWith(code).all()) {
            throw new ForbiddenException("You can only grant permissions you hold yourself.");
        }
    }

    private void requireSupported(final Permission permission) {
        if (PermissionCode.ACCESS_MANAGE.name().equals(permission.getCode()) && !accessAdministrationService.isSuperAdministrator()) {
            throw new ForbiddenException("Access administration is granted through the controlled bootstrap procedure.");
        }

        if (PermissionCode.find(permission.getCode()).isEmpty()) {
            throw ValidationException.field("permission_id", "Choose a permission from the catalogue, such as RECORD_READ.");
        }
    }

    private void requireEditableRole(final Role role) {
        if (RoleCodes.SYSTEM_SUPER_ADMIN.equals(role.getCode())
                || (role.isSystemRole() && !accessAdministrationService.isSuperAdministrator())) {
            throw new ForbiddenException(UserMessages.SYSTEM_ROLE_LOCKED);
        }
    }
}
