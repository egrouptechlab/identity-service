package com.egroup.creawmerl.platform.usermanagement.service.role;

import com.egroup.creawmerl.shared.security.PermissionArea;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.MapUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateRoleDto;
import com.egroup.creawmerl.platform.usermanagement.dto.RoleDetailResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.RolePermissionResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.RoleResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateRoleDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.RoleMapper;
import com.egroup.creawmerl.platform.usermanagement.mapper.RolePermissionMapper;
import com.egroup.creawmerl.platform.usermanagement.model.Permission;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.RoleCodes;
import com.egroup.creawmerl.platform.usermanagement.service.access.AccessAdministrationService;
import com.egroup.creawmerl.platform.usermanagement.model.RolePermission;
import com.egroup.creawmerl.platform.usermanagement.repository.PermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RolePermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RoleRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.Authority;
import com.egroup.creawmerl.platform.usermanagement.service.access.GrantResolver;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;
import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * Manages role metadata and lifecycle without changing role codes. System-role edits require a
 * super administrator; its own bundle remains locked. Activation and deactivation preserve grant
 * coverage and the caller's user-management access.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateRoleDto NO_CHANGES = new UpdateRoleDto(null, null, null, null);

    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final PermissionEvaluator permissionEvaluator;
    private final GrantResolver grantResolver;
    private final AccessAdministrationService accessAdministrationService;
    private final RoleMapper roleMapper;
    private final RolePermissionMapper rolePermissionMapper;

    @Transactional(readOnly = true)
    public PaginatedResponseDto<RoleResponseDto> listRoles(final FiltersDto filters) {
        return PaginatedResponseDto.from(roleRepository.findWithFilters(filters, filters.toPageable()), roleMapper::toDto);
    }

    /** One role; with {@code include=permissions}, its grants (retired ones included). */
    @Transactional(readOnly = true)
    public RoleDetailResponseDto getRole(final int roleId, final boolean includePermissions) {
        Role role = roleRepository.findById(roleId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (!includePermissions) {
            return new RoleDetailResponseDto(roleMapper.toDto(role), null);
        }
        Map<Integer, Permission> permissionsById = MapUtils.indexBy(permissionRepository.findAll(), Permission::getId);
        List<RolePermissionResponseDto> grants = rolePermissionRepository.findByRoleId(roleId).stream()
                .sorted(Comparator.comparing(RolePermission::getId))
                .map(grant -> rolePermissionMapper.toDto(grant, role, permissionsById.get(grant.getPermissionId())))
                .toList();
        return new RoleDetailResponseDto(roleMapper.toDto(role), grants);
    }

    /** Roles that aren't deleted, by name, for the shared reference data; any signed-in user may read them. */
    @Transactional(readOnly = true)
    public List<RoleResponseDto> listRoleOptions() {
        return roleMapper.toDtoList(roleRepository.findByDeletedFalseOrderByName());
    }

    /** Creates an active role with no permissions; 422 when the code is already used, retired roles included. */
    @Auditable
    @Transactional
    public RoleResponseDto createRole(final CreateRoleDto dto) {
        if (RoleCodes.SYSTEM_SUPER_ADMIN.equalsIgnoreCase(dto.code())) {
            throw new ForbiddenException("The super administrator role is provisioned through controlled bootstrap.");
        }
        if (roleRepository.existsByCodeIgnoreCase(dto.code())) {
            throw ValidationException.duplicate("code", "A role with this code already exists.");
        }
        Role role = new Role();
        role.setCode(dto.code());
        role.setName(dto.name().trim());
        role.setDescription(dto.description());
        roleRepository.saveAndFlush(role);
        log.info("[ROLE][Create] role created: roleId={}, code={}", role.getId(), role.getCode());
        return roleMapper.toDto(role);
    }

    /** Updates role metadata or status after checking system-role protection and grant coverage. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public RoleResponseDto updateRole(final int roleId, final UpdateRoleDto dto) {
        return changeRole(roleId, dto, null);
    }

    /** Soft-deletes the role, with the same checks as switching it off (USER_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public RoleResponseDto deleteRole(final int roleId) {
        return changeRole(roleId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted role (USER_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public RoleResponseDto restoreRole(final int roleId) {
        return changeRole(roleId, NO_CHANGES, false);
    }

    private RoleResponseDto changeRole(final int roleId, final UpdateRoleDto dto, final Boolean deleted) {
        Role role = roleRepository.findById(roleId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (RoleCodes.SYSTEM_SUPER_ADMIN.equals(role.getCode())
                || (role.isSystemRole() && !accessAdministrationService.isSuperAdministrator())) {
            throw new ForbiddenException(UserMessages.SYSTEM_ROLE_LOCKED);
        }
        if (!accessAdministrationService.isSuperAdministrator()
                && userRoleRepository.findActivePermissionCodes(roleId).contains(PermissionCode.ACCESS_MANAGE.name())) {
            throw new ForbiddenException("Access administration is managed through the controlled bootstrap procedure.");
        }
        boolean wasActive = role.isActive();
        // Before applying the change: the check reads the database, which Hibernate flushes first.
        boolean callerCoversHolders = permissionEvaluator.coversAccessOfAll(userRoleRepository.findActiveHolderIds(roleId));

        if (dto.name() != null) role.setName(dto.name().trim());
        if (dto.description() != null) role.setDescription(trimToNull(dto.description()));
        applyStatus(role, dto.status(), dto.statusDescription(), deleted);

        if (wasActive && !role.isActive()) requireCanDisable(roleId, callerCoversHolders);
        if (!wasActive && role.isActive()) requireCanReactivate(roleId);

        roleRepository.saveAndFlush(role);
        log.info("[ROLE][Change] role {}: roleId={}, code={}, status={}", describeChange(deleted), roleId, role.getCode(), role.getStatus());
        return roleMapper.toDto(role);
    }

    /** 403 unless the caller covers every holder's access and keeps user and permission management without the role. */
    private void requireCanDisable(final int roleId, final boolean callerCoversHolders) {
        if (!callerCoversHolders) {
            throw new ForbiddenException("You can't disable a role held by someone with more access than your own.");
        }
        Authority authorityWithoutRole = grantResolver.resolveAuthorityWithout(CurrentUser.requireId(), row -> row.roleId().equals(roleId));
        if (permissionEvaluator.getAuthority().coversAll(PermissionCode.namesIn(PermissionArea.USER))
                && !authorityWithoutRole.coversAll(PermissionCode.namesIn(PermissionArea.USER))) {
            throw new ForbiddenException("You can't disable the role that gives you user and permission management.");
        }
    }

    /** 403 unless the caller holds, for all pillars, every permission the role grants. */
    private void requireCanReactivate(final int roleId) {
        List<String> codes = userRoleRepository.findActivePermissionCodes(roleId);
        List<GrantResponseDto> everywhere = codes.stream()
                .map(code -> new GrantResponseDto(code, null)).toList();
        if (!permissionEvaluator.getAuthority().coversGrants(everywhere)) {
            throw new ForbiddenException("You can't reactivate a role with more access than you hold yourself.");
        }
    }
}
