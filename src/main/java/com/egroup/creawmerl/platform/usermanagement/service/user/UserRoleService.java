package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.MapUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateUserRoleDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateStatusDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserRoleFiltersDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserRoleResponseDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserRoleMapper;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.RoleCodes;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.UserRole;
import com.egroup.creawmerl.platform.usermanagement.repository.RoleRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.AccessAdministrationService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarDirectory;
import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * Manages pillar-scoped role assignments, checking grant coverage and canonical-role delegation.
 * Super-admin assignments remain bootstrap-only; managing other access administrators requires
 * an active system super administrator.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserRoleService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateStatusDto NO_CHANGES = new UpdateStatusDto(null);

    private final UserRoleRepository userRoleRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PillarDirectory pillarDirectory;
    private final PermissionEvaluator permissionEvaluator;
    private final AccessAdministrationService accessAdministrationService;
    private final UserRoleMapper userRoleMapper;

    @Transactional(readOnly = true)
    public PaginatedResponseDto<UserRoleResponseDto> listAssignments(final UserRoleFiltersDto filters) {
        Page<UserRole> page = userRoleRepository.findWithFilters(filters, filters.toPageable());
        Map<Integer, User> users = MapUtils.indexBy(userRepository.findAllById(page.getContent().stream().map(UserRole::getUserId).toList()), User::getId);
        Map<Integer, Role> roles = MapUtils.indexBy(roleRepository.findAll(), Role::getId);
        Map<Integer, String> pillarNames = pillarDirectory.findNamesById();

        return PaginatedResponseDto.from(page, assignment ->
                userRoleMapper.toDto(assignment, users.get(assignment.getUserId()), roles.get(assignment.getRoleId()), pillarNames.get(assignment.getPillarId())));
    }

    /**
     * Gives a user a role, for one pillar or for all when {@code pillarId} is null.
     *
     * @throws ValidationException 422 for an inactive user, role or pillar, or an assignment that already exists
     *                             (switch the existing one back on instead)
     * @throws ForbiddenException  403 when the role grants a permission the caller does not hold
     */
    @Auditable
    @Transactional
    public UserRoleResponseDto assignRole(final CreateUserRoleDto dto) {
        User user = userRepository.findById(dto.userId()).filter(User::isEnabled)
                .orElseThrow(() -> ValidationException.field("user_id", "Choose an active user."));
        Role role = roleRepository.findById(dto.roleId()).filter(Role::isActive)
                .orElseThrow(() -> ValidationException.field("role_id", UserMessages.CHOOSE_ACTIVE_ROLE));
        if (dto.pillarId() != null && !pillarDirectory.isActive(dto.pillarId())) {
            throw ValidationException.field("pillar_id", "Choose an active pillar, or none for all pillars.");
        }
        if (userRoleRepository.findAssignment(user.getId(), role.getId(), dto.pillarId()).isPresent()) {
            throw ValidationException.duplicate("role_id", "This user already has this role for this scope. Switch the existing assignment back on instead.");
        }
        boolean delegated = isDelegatedChange(user.getId(), role);
        if (!delegated) requireCanGrantRole(role.getId(), dto.pillarId());

        UserRole assignment = new UserRole();
        assignment.setUserId(user.getId());
        assignment.setRoleId(role.getId());
        assignment.setPillarId(dto.pillarId());
        userRoleRepository.saveAndFlush(assignment);
        log.info("[USER_ROLE][Create] role assigned: userRoleId={}, userId={}, roleId={}, pillarId={}, delegated={}", assignment.getId(), user.getId(), role.getId(), dto.pillarId(), delegated);

        return toDto(assignment, user, role);
    }

    /** Switches an assignment on or off. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public UserRoleResponseDto updateAssignment(final int assignmentId, final UpdateStatusDto dto) {
        return changeAssignment(assignmentId, dto, null);
    }

    /** Soft-deletes the role assignment, with the same checks as switching it off (USER_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public UserRoleResponseDto deleteAssignment(final int assignmentId) {
        return changeAssignment(assignmentId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted role assignment (USER_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public UserRoleResponseDto restoreAssignment(final int assignmentId) {
        return changeAssignment(assignmentId, NO_CHANGES, false);
    }

    private UserRoleResponseDto changeAssignment(final int assignmentId, final UpdateStatusDto dto, final Boolean deleted) {
        UserRole assignment = userRoleRepository.findById(assignmentId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        User user = userRepository.findById(assignment.getUserId()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        Role role = roleRepository.findById(assignment.getRoleId()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        boolean wasActive = assignment.isActive();
        boolean delegated = isDelegatedChange(user.getId(), role);
        // Before applying the change: the check reads the database, which Hibernate flushes first.
        boolean callerCoversHolder = permissionEvaluator.coversAccessOf(assignment.getUserId());
        applyStatus(assignment, dto.status(), null, deleted);

        if (wasActive && !assignment.isActive() && !delegated) requireCanRevoke(assignment, callerCoversHolder);
        if (!wasActive && assignment.isActive()) requireCanReactivate(assignment, user, role, delegated);

        userRoleRepository.saveAndFlush(assignment);
        log.info("[USER_ROLE][Change] role assignment {}: userRoleId={}, userId={}, roleId={}, status={}", describeChange(deleted), assignmentId, assignment.getUserId(), assignment.getRoleId(), assignment.getStatus());
        return toDto(assignment, user, role);
    }

    /** 403 for revoking your own role, or a role from someone with more access than your own. */
    private void requireCanRevoke(final UserRole assignment, final boolean callerCoversHolder) {
        if (assignment.getUserId() == CurrentUser.requireId()) {
            throw new ForbiddenException("You can't revoke your own role.");
        }
        if (!callerCoversHolder) {
            throw new ForbiddenException("You can't revoke a role from someone with more access than your own.");
        }
    }

    /** 422 when the role, user or pillar is no longer active; 403 when the caller couldn't grant the role now. */
    private void requireCanReactivate(final UserRole assignment, final User user, final Role role, final boolean delegated) {
        if (!role.isActive()) throw ValidationException.field("role_id", "The role is not active.");
        if (!user.isEnabled()) throw ValidationException.field("user_id", "The user is not active.");
        if (assignment.getPillarId() != null && !pillarDirectory.isActive(assignment.getPillarId())) {
            throw ValidationException.field("pillar_id", "The pillar is not active.");
        }
        if (!delegated) requireCanGrantRole(role.getId(), assignment.getPillarId());
    }

    private boolean isDelegatedChange(final int userId, final Role role) {
        if (RoleCodes.SYSTEM_SUPER_ADMIN.equals(role.getCode())) {
            throw new ForbiddenException("Super administrators are assigned through controlled bootstrap.");
        }
        if (accessAdministrationService.isSuperAdministrator()) return false;
        if (RoleCodes.SYSTEM_ADMIN.equals(role.getCode())) {
            throw new ForbiddenException("Access administrators are managed through the controlled bootstrap procedure.");
        }
        if (!accessAdministrationService.isAccessAdministrator()) return false;
        accessAdministrationService.requireManagedTarget(userId);
        return accessAdministrationService.canDelegate(role);
    }

    /** 403 unless the caller holds every permission of the role for this pillar, or for all pillars when it is null. */
    private void requireCanGrantRole(final int roleId, final Integer pillarId) {
        List<String> codes = userRoleRepository.findActivePermissionCodes(roleId);
        if (codes.contains(PermissionCode.ACCESS_MANAGE.name()) && !accessAdministrationService.isSuperAdministrator()) {
            throw new ForbiddenException("Access administrators are assigned through the controlled bootstrap procedure.");
        }
        List<GrantResponseDto> granted = codes.stream()
                .map(code -> new GrantResponseDto(code, pillarId)).toList();
        if (!permissionEvaluator.getAuthority().coversGrants(granted)) {
            throw new ForbiddenException("You can't grant more access than you hold yourself.");
        }
    }

    private UserRoleResponseDto toDto(final UserRole assignment, final User user, final Role role) {
        Integer pillarId = assignment.getPillarId();
        return userRoleMapper.toDto(assignment, user, role, pillarId == null ? null : pillarDirectory.findNamesById().get(pillarId));
    }
}
