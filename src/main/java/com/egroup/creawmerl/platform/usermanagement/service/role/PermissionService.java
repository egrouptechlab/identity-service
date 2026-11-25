package com.egroup.creawmerl.platform.usermanagement.service.role;

import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.MapUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.CreatePermissionDto;
import com.egroup.creawmerl.platform.usermanagement.dto.PermissionMatrixResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.PermissionResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.RolePermissionResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdatePermissionDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.PermissionMapper;
import com.egroup.creawmerl.platform.usermanagement.mapper.RoleMapper;
import com.egroup.creawmerl.platform.usermanagement.mapper.RolePermissionMapper;
import com.egroup.creawmerl.platform.usermanagement.model.Permission;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.RolePermission;
import com.egroup.creawmerl.platform.usermanagement.repository.PermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RolePermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RoleRepository;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * The permission catalogue (Task 01 §5.2): the list, the role-permission matrix, and creating and
 * renaming permissions. Codes and modules are immutable and codes unique ignoring case.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PermissionService {

    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final RoleRepository roleRepository;
    private final PermissionMapper permissionMapper;
    private final RoleMapper roleMapper;
    private final RolePermissionMapper rolePermissionMapper;

    @Transactional(readOnly = true)
    public PaginatedResponseDto<PermissionResponseDto> listPermissions(final FiltersDto filters) {
        return PaginatedResponseDto.from(permissionRepository.findWithFilters(filters, filters.toPageable()), permissionMapper::toDto);
    }

    /** {@code catalog=matrix}: roles, permissions and every grant (retired included). */
    @Transactional(readOnly = true)
    public PermissionMatrixResponseDto getMatrix() {
        List<Role> allRoles = roleRepository.findAll();
        List<Role> roles = allRoles.stream().filter(role -> !role.isDeleted()).sorted(Comparator.comparing(Role::getId)).toList();

        List<Permission> permissions = permissionRepository.findAll().stream().sorted(Comparator.comparing(Permission::getId)).toList();
        Map<Integer, Role> rolesById = MapUtils.indexBy(allRoles, Role::getId);
        Map<Integer, Permission> permissionsById = MapUtils.indexBy(permissions, Permission::getId);
        List<RolePermissionResponseDto> grants = rolePermissionRepository.findAll().stream()
                .sorted(Comparator.comparing(RolePermission::getId))
                .map(grant -> rolePermissionMapper.toDto(grant, rolesById.get(grant.getRoleId()), permissionsById.get(grant.getPermissionId())))
                .toList();
        return new PermissionMatrixResponseDto(roleMapper.toDtoList(roles), permissionMapper.toDtoList(permissions), grants);
    }

    /** Creates a permission; 422 when the code is already used, retired permissions included. */
    @Auditable
    @Transactional
    public PermissionResponseDto createPermission(final CreatePermissionDto dto) {
        PermissionCode code = PermissionCode.find(dto.code())
                .orElseThrow(() -> ValidationException.field("code", "Use a code the service checks, such as RECORD_READ."));
        if (!code.area().name().equals(dto.module())) {
            throw ValidationException.field("module", "Use " + code.area().name() + ", the area of " + code.name() + ".");
        }
        if (permissionRepository.existsByCodeIgnoreCase(dto.code())) {
            throw ValidationException.duplicate("code", "A permission with this code already exists.");
        }
        Permission permission = new Permission();
        permission.setCode(dto.code());
        permission.setModule(dto.module());
        permission.setName(dto.name().trim());
        permission.setDescription(dto.description());
        permissionRepository.saveAndFlush(permission);
        log.info("[PERMISSION][Create] permission created: permissionId={}, code={}", permission.getId(), permission.getCode());
        return permissionMapper.toDto(permission);
    }

    /** Only the name and description change; code and module are immutable. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public PermissionResponseDto updatePermission(final int permissionId, final UpdatePermissionDto dto) {
        Permission permission = permissionRepository.findById(permissionId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (PermissionCode.find(permission.getCode()).isEmpty()) {
            throw ValidationException.field("code", "Legacy permissions cannot be changed.");
        }
        if (dto.name() != null) permission.setName(dto.name().trim());
        if (dto.description() != null) permission.setDescription(trimToNull(dto.description()));
        permissionRepository.saveAndFlush(permission);
        log.info("[PERMISSION][Update] permission updated: permissionId={}, code={}", permissionId, permission.getCode());
        return permissionMapper.toDto(permission);
    }
}
