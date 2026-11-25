package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.util.MapUtils;
import com.egroup.creawmerl.platform.usermanagement.dto.AccessCatalogResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.PillarOptionResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserListItemResponseDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.RoleMapper;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserMapper;
import com.egroup.creawmerl.platform.usermanagement.model.Permission;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.UserRole;
import com.egroup.creawmerl.platform.usermanagement.repository.PermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RoleRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarDirectory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Read-only user views: the {@code /admin/users} list and its two catalogs, protected by
 * {@code USERS_READ}. Other people's phone numbers and emails are masked.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserQueryService {

    static final String ALL_PILLARS = "All pillars";

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final PillarDirectory pillarDirectory;
    private final UserMapper userMapper;
    private final RoleMapper roleMapper;

    /** A page of users, with the derived {@code role_names}, {@code scope_names} and {@code active_role_count}. */
    public PaginatedResponseDto<UserListItemResponseDto> listUsers(final FiltersDto filters) {
        int viewerId = CurrentUser.requireId();

        Page<User> page = userRepository.findWithFilters(filters, filters.toPageable());
        List<Integer> userIds = page.getContent().stream().map(User::getId).toList();
        Map<Integer, List<UserRole>> assignmentsByUser = userRoleRepository.findByUserIdInAndDeletedFalse(userIds).stream()
                .collect(Collectors.groupingBy(UserRole::getUserId));
        Map<Integer, Role> rolesById = MapUtils.indexBy(roleRepository.findAll(), Role::getId);
        Map<Integer, String> pillarNames = pillarDirectory.findNamesById();

        return PaginatedResponseDto.from(page, user ->
                toListItem(user, viewerId, assignmentsByUser.getOrDefault(user.getId(), List.of()), rolesById, pillarNames));
    }

    /** {@code catalog=access}: pillars, roles, the permission count and how many users hold several roles. */
    public AccessCatalogResponseDto getAccessCatalog() {
        long permissionCount = permissionRepository.findAll().stream().filter(Permission::isActive).count();
        long multiRoleUsers = userRoleRepository.findAll().stream()
                .filter(UserRole::isActive)
                .collect(Collectors.groupingBy(UserRole::getUserId, Collectors.counting()))
                .values().stream().filter(roleCount -> roleCount > 1).count();
        List<Role> roles = roleRepository.findAll().stream()
                .filter(role -> !role.isDeleted())
                .sorted(Comparator.comparing(Role::getId))
                .toList();
        return new AccessCatalogResponseDto(listPillarOptions(), roleMapper.toDtoList(roles), permissionCount, multiRoleUsers);
    }

    /** {@code catalog=pillars}: the scope picker's choices. */
    public List<PillarOptionResponseDto> getPillarCatalog() {
        return listPillarOptions();
    }

    private UserListItemResponseDto toListItem(final User user, final int viewerId, final List<UserRole> assignments,
                                               final Map<Integer, Role> rolesById, final Map<Integer, String> pillarNames) {
        List<UserRole> activeAssignments = assignments.stream()
                .filter(UserRole::isActive)
                .filter(assignment -> rolesById.containsKey(assignment.getRoleId()) && rolesById.get(assignment.getRoleId()).isActive())
                .toList();
        String roleNames = activeAssignments.stream()
                .map(assignment -> rolesById.get(assignment.getRoleId()).getName())
                .distinct().sorted()
                .collect(Collectors.joining(", "));
        String scopeNames = activeAssignments.stream()
                .map(assignment -> assignment.getPillarId() == null ? ALL_PILLARS : pillarNames.getOrDefault(assignment.getPillarId(), ""))
                .distinct().sorted()
                .collect(Collectors.joining(", "));
        return userMapper.toListItemDto(userMapper.toDtoForViewer(user, viewerId), roleNames, scopeNames, activeAssignments.size());
    }

    private List<PillarOptionResponseDto> listPillarOptions() {
        return pillarDirectory.listActivePillarOptions();
    }
}
