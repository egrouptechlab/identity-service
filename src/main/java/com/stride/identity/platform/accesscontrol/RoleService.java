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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates and edits platform roles for the roles and permissions editor. Later tasks extend this
 * service with grant and revoke; every write here is audited in the same transaction, mirroring
 * {@code UserService}'s pattern.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RoleService {

    private static final String MERCHANT_ROLE_PREFIX = "MERCHANT_";
    private static final String STALE_ROLE = "This role changed since you loaded it. Refresh and try again.";
    private static final String LOCKED_ROLE = "This role is locked and can't be edited.";

    private final RoleRepository roleRepository;
    private final AuditWriter audit;
    private final Clock clock;

    /**
     * Creates a new role with no permissions. Refuses a code already in use, whether by an active
     * role or one that was soft-deleted — resurrecting a deleted role is a separate decision, left
     * to whoever makes it, so this always refuses rather than reviving the old row.
     */
    @Transactional
    public RoleCatalogueResponse createRole(CreateRoleRequest request, AccessSession actor) {
        String code = request.getCode();
        if (roleRepository.existsByCode(code)) {
            throw ValidationException.duplicate("code", "A role with this code already exists.");
        }
        Role role = roleRepository.save(newRole(request));
        recordAudit(role.getId(), actor, Map.of("code", role.getCode(), "name", role.getName()));
        log.info("[Roles][Create] role created: roleId={}, code={}, actorId={}", role.getId(), role.getCode(), actor.principalId());
        return RoleCatalogueResponse.builder()
                .code(role.getCode())
                .name(role.getName())
                .description(role.getDescription())
                .audience(isMerchantRole(role.getCode()) ? "MERCHANT" : "STAFF")
                .permissions(List.of())
                .locked(EditableRoles.isLocked(role.getCode()))
                .updatedAt(role.getUpdatedAt())
                .build();
    }

    /**
     * Edits a non-locked role's {@code name}/{@code description}. Refuses a locked role (see
     * {@link EditableRoles#isLocked(String)}) and refuses a stale {@code updatedAt} rather than
     * silently overwriting a change the caller never saw.
     */
    @Transactional
    public RoleCatalogueResponse updateRole(String code, UpdateRoleRequest request, AccessSession actor) {
        Role role = requireRole(code);
        if (EditableRoles.isLocked(role.getCode())) {
            throw new ForbiddenException(LOCKED_ROLE);
        }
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
        return RoleCatalogueResponse.builder()
                .code(role.getCode())
                .name(role.getName())
                .description(role.getDescription())
                .audience(isMerchantRole(role.getCode()) ? "MERCHANT" : "STAFF")
                .permissions(List.copyOf(role.permissionCodes()))
                .locked(EditableRoles.isLocked(role.getCode()))
                .updatedAt(role.getUpdatedAt())
                .build();
    }

    private Role requireRole(String code) {
        return roleRepository.findByCodeAndDeletedFalse(code)
                .orElseThrow(() -> new NotFoundException("Role not found."));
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

    private void recordAudit(long roleId, AccessSession actor, Map<String, ?> newValues) {
        audit.record(AuditEntry.performedBy(actor).action(AuditAction.ROLE_CREATED).entityType(AuditEntityType.ROLE)
                .entityId(roleId).newValues(newValues).build());
    }

    private void recordAudit(AuditAction action, long roleId, AccessSession actor, Map<String, ?> oldValues, Map<String, ?> newValues) {
        audit.record(AuditEntry.performedBy(actor).action(action).entityType(AuditEntityType.ROLE)
                .entityId(roleId).oldValues(oldValues).newValues(newValues).build());
    }

    private static boolean isMerchantRole(String code) {
        return code != null && code.startsWith(MERCHANT_ROLE_PREFIX);
    }
}
