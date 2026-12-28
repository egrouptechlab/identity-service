package com.stride.identity.platform.accesscontrol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.reference.ActiveStatus;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import com.stride.identity.shared.exception.ConflictException;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class RoleServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-28T09:00:00Z");
    private final AccessSession admin = new AccessSession(PrincipalType.USER, 1L, "family");

    private RoleRepository roles;
    private RolePermissionRepository rolePermissions;
    private PermissionRepository permissions;
    private AuditWriter audit;
    private RoleService roleService;

    @BeforeEach
    void setUp() {
        roles = mock(RoleRepository.class);
        rolePermissions = mock(RolePermissionRepository.class);
        permissions = mock(PermissionRepository.class);
        audit = mock(AuditWriter.class);
        roleService = new RoleService(roles, rolePermissions, permissions, audit, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createRoleStoresAFreshRoleWithNoPermissionsAndAuditsIt() {
        when(roles.existsByCode("PSP_SUPPORT_AGENT")).thenReturn(false);
        when(roles.save(any(Role.class))).thenAnswer(call -> {
            Role role = call.getArgument(0);
            role.setId(42L);
            return role;
        });

        CreateRoleRequest request = CreateRoleRequest.builder()
                .code("PSP_SUPPORT_AGENT")
                .name("Support agent")
                .description("Handles tier-1 support tickets.")
                .build();

        RoleCatalogueResponse result = roleService.createRole(request, admin);

        assertThat(result.getCode()).isEqualTo("PSP_SUPPORT_AGENT");
        assertThat(result.getName()).isEqualTo("Support agent");
        assertThat(result.getDescription()).isEqualTo("Handles tier-1 support tickets.");
        assertThat(result.getAudience()).isEqualTo("STAFF");
        assertThat(result.isLocked()).isFalse();
        assertThat(result.getPermissions()).isEmpty();

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().getAction()).isEqualTo(AuditAction.ROLE_CREATED);
        assertThat(entry.getValue().getEntityType()).isEqualTo(AuditEntityType.ROLE);
        assertThat(entry.getValue().getEntityId()).isEqualTo(42L);
        assertThat(entry.getValue().getUserAccountId()).isEqualTo(1L);
    }

    @Test
    void createRoleRefusesACodeAlreadyInUse() {
        when(roles.existsByCode("PSP_SUPPORT_AGENT")).thenReturn(false);
        when(roles.save(any(Role.class))).thenAnswer(call -> {
            Role role = call.getArgument(0);
            role.setId(42L);
            return role;
        });
        roleService.createRole(CreateRoleRequest.builder().code("PSP_SUPPORT_AGENT").name("Support agent").build(), admin);

        when(roles.existsByCode("PSP_SUPPORT_AGENT")).thenReturn(true);

        assertThatThrownBy(() -> roleService.createRole(
                CreateRoleRequest.builder().code("PSP_SUPPORT_AGENT").name("Support agent, take two").build(), admin))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("already exists");
        verify(roles, times(1)).save(any(Role.class));
    }

    private static Role existingRole(String code, Instant updatedAt) {
        Role role = new Role();
        role.setId(42L);
        role.setCode(code);
        role.setName("Support agent");
        role.setDescription("Handles tier-1 support tickets.");
        role.setDeleted(false);
        role.setStatus(ActiveStatus.ACTIVE);
        role.setPermissions(new HashSet<>());
        role.setCreatedAt(NOW.minusSeconds(3600));
        role.setUpdatedAt(updatedAt);
        return role;
    }

    @Test
    void updateRoleChangesNameAndDescriptionAndAuditsIt() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(roles.save(any(Role.class))).thenAnswer(call -> call.getArgument(0));

        UpdateRoleRequest request = UpdateRoleRequest.builder()
                .name("Senior support agent")
                .description("Handles tier-1 and tier-2 support tickets.")
                .updatedAt(role.getUpdatedAt())
                .build();

        RoleCatalogueResponse result = roleService.updateRole("PSP_SUPPORT_AGENT", request, admin);

        assertThat(result.getName()).isEqualTo("Senior support agent");
        assertThat(result.getDescription()).isEqualTo("Handles tier-1 and tier-2 support tickets.");
        assertThat(result.getUpdatedAt()).isAfter(NOW.minusSeconds(60));
        assertThat(result.isLocked()).isFalse();

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().getAction()).isEqualTo(AuditAction.ROLE_UPDATED);
        assertThat(entry.getValue().getEntityType()).isEqualTo(AuditEntityType.ROLE);
        assertThat(entry.getValue().getEntityId()).isEqualTo(42L);
    }

    @Test
    void updateRoleRefusesAStaleUpdatedAt() {
        Instant currentUpdatedAt = NOW.minusSeconds(60);
        Role role = existingRole("PSP_SUPPORT_AGENT", currentUpdatedAt);
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));

        Instant staleUpdatedAt = currentUpdatedAt.minusSeconds(120);
        UpdateRoleRequest request = UpdateRoleRequest.builder()
                .name("Senior support agent")
                .description("Handles tier-1 and tier-2 support tickets.")
                .updatedAt(staleUpdatedAt)
                .build();

        assertThatThrownBy(() -> roleService.updateRole("PSP_SUPPORT_AGENT", request, admin))
                .isInstanceOf(ConflictException.class);

        assertThat(role.getName()).isEqualTo("Support agent");
        assertThat(role.getDescription()).isEqualTo("Handles tier-1 support tickets.");
        assertThat(role.getUpdatedAt()).isEqualTo(currentUpdatedAt);
        verify(roles, times(0)).save(any(Role.class));
    }

    @Test
    void updateRoleRefusesALockedRole() {
        Role role = existingRole("PSP_SUPER_ADMIN", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("PSP_SUPER_ADMIN")).thenReturn(Optional.of(role));

        UpdateRoleRequest request = UpdateRoleRequest.builder()
                .name("Not actually allowed")
                .description("Should be refused.")
                .updatedAt(role.getUpdatedAt())
                .build();

        assertThatThrownBy(() -> roleService.updateRole("PSP_SUPER_ADMIN", request, admin))
                .isInstanceOf(ForbiddenException.class);

        verify(roles, times(0)).save(any(Role.class));
    }

    private static Permission permission(long id, String code) {
        Permission permission = new Permission();
        ReflectionTestUtils.setField(permission, "id", id);
        ReflectionTestUtils.setField(permission, "code", code);
        return permission;
    }

    private static RolePermission rolePermissionRow(long id, long roleId, long permissionId, boolean deleted) {
        RolePermission row = new RolePermission();
        row.setId(id);
        row.setRoleId(roleId);
        row.setPermissionId(permissionId);
        row.setDeleted(deleted);
        return row;
    }

    // --- grantPermission ---

    @Test
    void grantPermissionRefusesAnUnknownOrInactivePermissionCode() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("psp.unknown.thing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roleService.grantPermission("PSP_SUPPORT_AGENT", "psp.unknown.thing", admin))
                .isInstanceOf(ValidationException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void grantPermissionRefusesALockedRole() {
        Role role = existingRole("PSP_SUPER_ADMIN", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("PSP_SUPER_ADMIN")).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> roleService.grantPermission("PSP_SUPER_ADMIN", "psp.merchant.view", admin))
                .isInstanceOf(ForbiddenException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void grantPermissionInsertsANewActiveRowWhenTheRoleDoesNotHaveItAtAll() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "psp.merchant.view");
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("psp.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.empty());
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));

        RoleCatalogueResponse result = roleService.grantPermission("PSP_SUPPORT_AGENT", "psp.merchant.view", admin);

        ArgumentCaptor<RolePermission> captor = ArgumentCaptor.forClass(RolePermission.class);
        verify(rolePermissions, times(1)).save(captor.capture());
        RolePermission saved = captor.getValue();
        assertThat(saved.getRoleId()).isEqualTo(role.getId());
        assertThat(saved.getPermissionId()).isEqualTo(7L);
        assertThat(saved.isDeleted()).isFalse();
        assertThat(result.getPermissions()).contains("psp.merchant.view");

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().getAction()).isEqualTo(AuditAction.ROLE_PERMISSION_GRANTED);
        assertThat(entry.getValue().getEntityType()).isEqualTo(AuditEntityType.ROLE);
        assertThat(entry.getValue().getEntityId()).isEqualTo(role.getId());
    }

    @Test
    void grantPermissionUndeletesAnExistingSoftDeletedRowInsteadOfInsertingASecondOne() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "psp.merchant.view");
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, true);
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("psp.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));

        roleService.grantPermission("PSP_SUPPORT_AGENT", "psp.merchant.view", admin);

        ArgumentCaptor<RolePermission> captor = ArgumentCaptor.forClass(RolePermission.class);
        verify(rolePermissions, times(1)).save(captor.capture());
        RolePermission saved = captor.getValue();
        assertThat(saved.getId()).isEqualTo(99L);
        assertThat(saved).isSameAs(existingRow);
        assertThat(saved.isDeleted()).isFalse();
    }

    @Test
    void grantPermissionRefusesAnAlreadyActivelyGrantedPermission() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "psp.merchant.view");
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, false);
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("psp.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));

        assertThatThrownBy(() -> roleService.grantPermission("PSP_SUPPORT_AGENT", "psp.merchant.view", admin))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("already has this permission");

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    // --- revokePermission ---

    @Test
    void revokePermissionRefusesALockedRole() {
        Role role = existingRole("PSP_SUPER_ADMIN", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("PSP_SUPER_ADMIN")).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> roleService.revokePermission("PSP_SUPER_ADMIN", "psp.merchant.view", admin))
                .isInstanceOf(ForbiddenException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void revokePermissionRefusesWhenThereIsNoGrantRowAtAll() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "psp.merchant.view");
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("psp.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roleService.revokePermission("PSP_SUPPORT_AGENT", "psp.merchant.view", admin))
                .isInstanceOf(NotFoundException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void revokePermissionRefusesWhenTheOnlyRowIsAlreadySoftDeleted() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "psp.merchant.view");
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, true);
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("psp.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));

        assertThatThrownBy(() -> roleService.revokePermission("PSP_SUPPORT_AGENT", "psp.merchant.view", admin))
                .isInstanceOf(NotFoundException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void revokePermissionOfRoleManageSucceedsWhenAnotherActiveHumanHolderRemains() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, Permissions.ROLE_MANAGE);
        role.setPermissions(new HashSet<>(Set.of(permission)));
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, false);
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode(Permissions.ROLE_MANAGE)).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));
        when(rolePermissions.existsActiveHumanHolder(Permissions.ROLE_MANAGE)).thenReturn(true);

        RoleCatalogueResponse result = roleService.revokePermission("PSP_SUPPORT_AGENT", Permissions.ROLE_MANAGE, admin);

        assertThat(existingRow.isDeleted()).isTrue();
        verify(rolePermissions, times(1)).save(existingRow);
        assertThat(result.getPermissions()).doesNotContain(Permissions.ROLE_MANAGE);

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().getAction()).isEqualTo(AuditAction.ROLE_PERMISSION_REVOKED);
    }

    @Test
    void revokePermissionOfRoleManageRollsBackWhenItWouldLeaveNoActiveHumanHolder() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, Permissions.ROLE_MANAGE);
        role.setPermissions(new HashSet<>(Set.of(permission)));
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, false);
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode(Permissions.ROLE_MANAGE)).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));
        when(rolePermissions.existsActiveHumanHolder(Permissions.ROLE_MANAGE)).thenReturn(false);

        assertThatThrownBy(() -> roleService.revokePermission("PSP_SUPPORT_AGENT", Permissions.ROLE_MANAGE, admin))
                .isInstanceOf(ForbiddenException.class);

        // Proves the method actually performed the tentative soft-delete and relies on @Transactional
        // to roll it back, per the brief's required approach (not a before-delete pre-check).
        verify(rolePermissions, times(1)).save(existingRow);
        assertThat(existingRow.isDeleted()).isTrue();
        verify(audit, times(0)).record(any());
    }

    @Test
    void revokingADifferentPermissionNeverChecksTheRoleManageGuardrailEvenIfItWouldBeTheLastHolderOfThatPermission() {
        Role role = existingRole("PSP_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "psp.merchant.view");
        role.setPermissions(new HashSet<>(Set.of(permission)));
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, false);
        when(roles.findByCodeAndDeletedFalse("PSP_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("psp.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));

        RoleCatalogueResponse result = roleService.revokePermission("PSP_SUPPORT_AGENT", "psp.merchant.view", admin);

        assertThat(existingRow.isDeleted()).isTrue();
        assertThat(result.getPermissions()).doesNotContain("psp.merchant.view");
        verify(rolePermissions, times(0)).existsActiveHumanHolder(any());

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().getAction()).isEqualTo(AuditAction.ROLE_PERMISSION_REVOKED);
    }
}
