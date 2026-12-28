package com.stride.identity.platform.accesscontrol;

import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.reference.ActiveStatus;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.DbTime;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates platform roles for the roles and permissions editor. Later tasks extend this service
 * with edit, grant and revoke; every write here is audited in the same transaction, mirroring
 * {@code UserService}'s pattern.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RoleService {

    private static final String MERCHANT_ROLE_PREFIX = "MERCHANT_";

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

    private static boolean isMerchantRole(String code) {
        return code != null && code.startsWith(MERCHANT_ROLE_PREFIX);
    }
}
