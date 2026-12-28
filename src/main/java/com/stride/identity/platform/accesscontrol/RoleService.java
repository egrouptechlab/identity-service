package com.stride.identity.platform.accesscontrol;

import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.reference.ActiveStatus;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.util.RowVersions;
import java.time.Clock;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The roles and permissions editor's writes: creates back-office roles, edits a role's
 * name/description, and grants or revokes its permissions. A locked role (see
 * {@link EditableRoles#isLocked(String)}, which includes every MERCHANT-audience role) is refused
 * on every write, and revoking the last usable grant of {@code backoffice.role.manage} is refused so
 * nobody is left able to manage access. Every write is audited in the same transaction, mirroring
 * {@code UserService}'s pattern.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RoleService {

    private static final String STALE_ROLE = "This role changed since you loaded it. Refresh and try again.";
    private static final String LOCKED_ROLE = "This role is locked and can't be edited.";
    private static final String LAST_ROLE_MANAGE_HOLDER = "Revoking this would leave no active user able to manage roles.";

    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionRepository permissionRepository;
    private final ActiveRoleAssignments activeRoleAssignments;
    private final AuditWriter audit;
    private final Clock clock;

    /**
     * Creates a new back-office role with no permissions. Refuses a MERCHANT-audience code (422):
     * the editor never creates merchant roles. Refuses a code already in use, whether by an active
     * role or one that was soft-deleted — resurrecting a deleted role is a separate decision, left
     * to whoever makes it, so this always refuses rather than reviving the old row.
     */
    @Transactional
    public RoleCatalogueResponse createRole(CreateRoleRequest request, AccessSession actor) {
        String code = request.getCode();
        if (EditableRoles.isMerchantRole(code)) {
            throw ValidationException.field("code", "Merchant roles can't be created here. Choose a back-office role code.");
        }
        if (roleRepository.existsByCode(code)) {
            throw ValidationException.duplicate("code", "A role with this code already exists.");
        }
        Role role = roleRepository.save(newRole(request));
        recordAudit(AuditAction.ROLE_CREATED, role.getId(), actor, null, Map.of("code", role.getCode(), "name", role.getName()));
        log.info("[Roles][Create] role created: roleId={}, code={}, actorId={}", role.getId(), role.getCode(), actor.principalId());
        return toResponse(role, List.of());
    }

    /**
     * Edits a non-locked role's {@code name}/{@code description}. Refuses a locked role (see
     * {@link EditableRoles#isLocked(String)}) and refuses a stale {@code updatedAt} rather than
     * silently overwriting a change the caller never saw.
     */
    @Transactional
    public RoleCatalogueResponse updateRole(String code, UpdateRoleRequest request, AccessSession actor) {
        Role role = requireEditableRole(code);
        RowVersions.requireCurrent(role.getUpdatedAt(), request.getUpdatedAt(), STALE_ROLE);

        String previousName = role.getName();
        String previousDescription = role.getDescription();
        role.setName(request.getName());
        role.setDescription(request.getDescription());
        role.setUpdatedAt(RowVersions.nextUpdatedAt(role.getUpdatedAt(), clock));
        roleRepository.save(role);

        recordAudit(AuditAction.ROLE_UPDATED, role.getId(), actor,
                Map.of("name", previousName, "description", nullToEmpty(previousDescription)),
                Map.of("name", role.getName(), "description", nullToEmpty(role.getDescription())));
        log.info("[Roles][Update] role updated: roleId={}, code={}, actorId={}", role.getId(), role.getCode(), actor.principalId());
        return toResponse(role, sorted(role.permissionCodes()));
    }

    /**
     * Grants {@code permissionCode} to a non-locked role. Refuses an unknown/inactive permission
     * code (422) and an already-active grant (422, no duplicate row). A previously granted then
     * revoked permission is un-deleted in place rather than inserted again, so its row identity is
     * preserved; either way the row's {@code updated_at} moves.
     */
    @Transactional
    public RoleCatalogueResponse grantPermission(String roleCode, String permissionCode, AccessSession actor) {
        Role role = requireEditableRole(roleCode);
        Permission permission = permissionRepository.findByCode(permissionCode)
                .orElseThrow(() -> ValidationException.field("permissionCode", "Unknown or inactive permission."));

        Optional<RolePermission> existing = rolePermissionRepository.findByRoleIdAndPermissionId(role.getId(), permission.getId());
        RolePermission grant;
        if (existing.isPresent() && !existing.get().isDeleted()) {
            throw ValidationException.duplicate("permissionCode", "This role already has this permission.");
        } else if (existing.isPresent()) {
            grant = existing.get();
            grant.setDeleted(false);
            grant.setUpdatedAt(RowVersions.nextUpdatedAt(grant.getUpdatedAt(), clock));
        } else {
            grant = new RolePermission();
            grant.setRoleId(role.getId());
            grant.setPermissionId(permission.getId());
            grant.setDeleted(false);
            grant.setCreatedAt(DbTime.now(clock));
            grant.setUpdatedAt(grant.getCreatedAt());
        }
        rolePermissionRepository.save(grant);

        recordAudit(AuditAction.ROLE_PERMISSION_GRANTED, role.getId(), actor, null, Map.of("permissionCode", permissionCode));
        log.info("[Roles][Grant] permission granted: roleId={}, code={}, permissionCode={}, actorId={}",
                role.getId(), role.getCode(), permissionCode, actor.principalId());
        return toResponse(role, withPermission(role, permissionCode, true));
    }

    /**
     * Revokes {@code permissionCode} from a non-locked role. Refuses when the role doesn't actively
     * hold it (404). Revoking {@code Permissions.ROLE_MANAGE} specifically is guarded: the
     * soft-delete is applied first, then {@link ActiveRoleAssignments#existsActiveHumanHolder(String)}
     * is checked against that already-applied state (the query flushes it first); if no user could
     * still use the permission on {@code /roles} — a live global assignment on an account that may
     * use its roles and whose back-office channel isn't blocked — this method throws
     * {@link ForbiddenException}, and {@code @Transactional} rolls the soft-delete back so the row
     * ends up still active. Revoking any other permission never runs that check.
     */
    @Transactional
    public RoleCatalogueResponse revokePermission(String roleCode, String permissionCode, AccessSession actor) {
        Role role = requireEditableRole(roleCode);
        RolePermission grant = permissionRepository.findByCode(permissionCode)
                .flatMap(permission -> rolePermissionRepository.findByRoleIdAndPermissionId(role.getId(), permission.getId()))
                .filter(rp -> !rp.isDeleted())
                .orElseThrow(() -> new NotFoundException("This role doesn't have this permission."));

        grant.setDeleted(true);
        grant.setUpdatedAt(RowVersions.nextUpdatedAt(grant.getUpdatedAt(), clock));
        rolePermissionRepository.save(grant);

        if (Permissions.ROLE_MANAGE.equals(permissionCode) && !activeRoleAssignments.existsActiveHumanHolder(Permissions.ROLE_MANAGE)) {
            throw new ForbiddenException(LAST_ROLE_MANAGE_HOLDER);
        }

        recordAudit(AuditAction.ROLE_PERMISSION_REVOKED, role.getId(), actor, null, Map.of("permissionCode", permissionCode));
        log.info("[Roles][Revoke] permission revoked: roleId={}, code={}, permissionCode={}, actorId={}",
                role.getId(), role.getCode(), permissionCode, actor.principalId());
        return toResponse(role, withPermission(role, permissionCode, false));
    }

    /** {@code role}'s current permission codes with {@code permissionCode} added or removed, sorted. */
    private static List<String> withPermission(Role role, String permissionCode, boolean granted) {
        TreeSet<String> codes = new TreeSet<>(role.permissionCodes());
        if (granted) {
            codes.add(permissionCode);
        } else {
            codes.remove(permissionCode);
        }
        return List.copyOf(codes);
    }

    private static List<String> sorted(Collection<String> codes) {
        return List.copyOf(new TreeSet<>(codes));
    }

    private static RoleCatalogueResponse toResponse(Role role, List<String> permissionCodes) {
        return RoleCatalogueResponse.builder()
                .code(role.getCode())
                .name(role.getName())
                .description(role.getDescription())
                .audience(EditableRoles.isMerchantRole(role.getCode()) ? "MERCHANT" : "STAFF")
                .permissions(permissionCodes)
                .locked(EditableRoles.isLocked(role.getCode()))
                .updatedAt(role.getUpdatedAt())
                .build();
    }

    /** {@code oldValues} may be {@code null} for an action that has no prior state to record. */
    private void recordAudit(AuditAction action, long roleId, AccessSession actor, Map<String, ?> oldValues, Map<String, ?> newValues) {
        audit.record(AuditEntry.performedBy(actor).action(action).entityType(AuditEntityType.ROLE)
                .entityId(roleId).oldValues(oldValues).newValues(newValues).build());
    }

    /** The live role with this code, refusing a locked one (403) before any write. */
    private Role requireEditableRole(String code) {
        Role role = roleRepository.findByCodeAndDeletedFalse(code)
                .orElseThrow(() -> new NotFoundException("Role not found."));
        if (EditableRoles.isLocked(role.getCode())) {
            throw new ForbiddenException(LOCKED_ROLE);
        }
        return role;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private Role newRole(CreateRoleRequest request) {
        Role role = new Role();
        role.setCode(request.getCode());
        role.setName(request.getName());
        role.setDescription(request.getDescription());
        role.setDeleted(false);
        role.setStatus(ActiveStatus.ACTIVE);
        role.setPermissions(new HashSet<>());
        role.setCreatedAt(DbTime.now(clock));
        role.setUpdatedAt(role.getCreatedAt());
        return role;
    }
}
