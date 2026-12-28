package com.stride.identity.platform.accesscontrol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.account.UserChannelAccess;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.reference.AccountStatus;
import com.stride.identity.platform.reference.ActiveStatus;
import com.stride.identity.platform.reference.ChannelAccessStatus;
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
import java.util.List;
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
    private RoleAssignmentRepository assignments;
    private UserAccountRepository accounts;
    private UserChannelAccessRepository channels;
    private RoleService roleService;

    @BeforeEach
    void setUp() {
        roles = mock(RoleRepository.class);
        rolePermissions = mock(RolePermissionRepository.class);
        permissions = mock(PermissionRepository.class);
        audit = mock(AuditWriter.class);
        assignments = mock(RoleAssignmentRepository.class);
        accounts = mock(UserAccountRepository.class);
        channels = mock(UserChannelAccessRepository.class);
        // The real rules, over mocked tables: the guardrail must count a holder exactly as request
        // authorization does, so these tests exercise ActiveRoleAssignments rather than stub it.
        ActiveRoleAssignments activeRoleAssignments = new ActiveRoleAssignments(assignments, accounts, mock(OrganisationUserRepository.class), channels);
        roleService = new RoleService(roles, rolePermissions, permissions, activeRoleAssignments, audit, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createRoleStoresAFreshRoleWithNoPermissionsAndAuditsIt() {
        when(roles.existsByCode("BACKOFFICE_SUPPORT_AGENT")).thenReturn(false);
        when(roles.save(any(Role.class))).thenAnswer(call -> {
            Role role = call.getArgument(0);
            role.setId(42L);
            return role;
        });

        CreateRoleRequest request = CreateRoleRequest.builder()
                .code("BACKOFFICE_SUPPORT_AGENT")
                .name("Support agent")
                .description("Handles tier-1 support tickets.")
                .build();

        RoleCatalogueResponse result = roleService.createRole(request, admin);

        assertThat(result.getCode()).isEqualTo("BACKOFFICE_SUPPORT_AGENT");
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
        when(roles.existsByCode("BACKOFFICE_SUPPORT_AGENT")).thenReturn(false);
        when(roles.save(any(Role.class))).thenAnswer(call -> {
            Role role = call.getArgument(0);
            role.setId(42L);
            return role;
        });
        roleService.createRole(CreateRoleRequest.builder().code("BACKOFFICE_SUPPORT_AGENT").name("Support agent").build(), admin);

        when(roles.existsByCode("BACKOFFICE_SUPPORT_AGENT")).thenReturn(true);

        assertThatThrownBy(() -> roleService.createRole(
                CreateRoleRequest.builder().code("BACKOFFICE_SUPPORT_AGENT").name("Support agent, take two").build(), admin))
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
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(roles.save(any(Role.class))).thenAnswer(call -> call.getArgument(0));

        UpdateRoleRequest request = UpdateRoleRequest.builder()
                .name("Senior support agent")
                .description("Handles tier-1 and tier-2 support tickets.")
                .updatedAt(role.getUpdatedAt())
                .build();

        RoleCatalogueResponse result = roleService.updateRole("BACKOFFICE_SUPPORT_AGENT", request, admin);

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
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", currentUpdatedAt);
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));

        Instant staleUpdatedAt = currentUpdatedAt.minusSeconds(120);
        UpdateRoleRequest request = UpdateRoleRequest.builder()
                .name("Senior support agent")
                .description("Handles tier-1 and tier-2 support tickets.")
                .updatedAt(staleUpdatedAt)
                .build();

        assertThatThrownBy(() -> roleService.updateRole("BACKOFFICE_SUPPORT_AGENT", request, admin))
                .isInstanceOf(ConflictException.class);

        assertThat(role.getName()).isEqualTo("Support agent");
        assertThat(role.getDescription()).isEqualTo("Handles tier-1 support tickets.");
        assertThat(role.getUpdatedAt()).isEqualTo(currentUpdatedAt);
        verify(roles, times(0)).save(any(Role.class));
    }

    @Test
    void updateRoleRefusesALockedRole() {
        Role role = existingRole("BACKOFFICE_SUPER_ADMIN", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPER_ADMIN")).thenReturn(Optional.of(role));

        UpdateRoleRequest request = UpdateRoleRequest.builder()
                .name("Not actually allowed")
                .description("Should be refused.")
                .updatedAt(role.getUpdatedAt())
                .build();

        assertThatThrownBy(() -> roleService.updateRole("BACKOFFICE_SUPER_ADMIN", request, admin))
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
        row.setCreatedAt(NOW.minusSeconds(7200));
        row.setUpdatedAt(NOW.minusSeconds(3600));
        return row;
    }

    // --- grantPermission ---

    @Test
    void grantPermissionRefusesAnUnknownOrInactivePermissionCode() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("psp.unknown.thing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roleService.grantPermission("BACKOFFICE_SUPPORT_AGENT", "psp.unknown.thing", admin))
                .isInstanceOf(ValidationException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void grantPermissionRefusesALockedRole() {
        Role role = existingRole("BACKOFFICE_SUPER_ADMIN", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPER_ADMIN")).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> roleService.grantPermission("BACKOFFICE_SUPER_ADMIN", "backoffice.merchant.view", admin))
                .isInstanceOf(ForbiddenException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void grantPermissionInsertsANewActiveRowWhenTheRoleDoesNotHaveItAtAll() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "backoffice.merchant.view");
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("backoffice.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.empty());
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));

        RoleCatalogueResponse result = roleService.grantPermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", admin);

        ArgumentCaptor<RolePermission> captor = ArgumentCaptor.forClass(RolePermission.class);
        verify(rolePermissions, times(1)).save(captor.capture());
        RolePermission saved = captor.getValue();
        assertThat(saved.getRoleId()).isEqualTo(role.getId());
        assertThat(saved.getPermissionId()).isEqualTo(7L);
        assertThat(saved.isDeleted()).isFalse();
        assertThat(result.getPermissions()).contains("backoffice.merchant.view");

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().getAction()).isEqualTo(AuditAction.ROLE_PERMISSION_GRANTED);
        assertThat(entry.getValue().getEntityType()).isEqualTo(AuditEntityType.ROLE);
        assertThat(entry.getValue().getEntityId()).isEqualTo(role.getId());
    }

    @Test
    void grantPermissionUndeletesAnExistingSoftDeletedRowInsteadOfInsertingASecondOne() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "backoffice.merchant.view");
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, true);
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("backoffice.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));

        roleService.grantPermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", admin);

        ArgumentCaptor<RolePermission> captor = ArgumentCaptor.forClass(RolePermission.class);
        verify(rolePermissions, times(1)).save(captor.capture());
        RolePermission saved = captor.getValue();
        assertThat(saved.getId()).isEqualTo(99L);
        assertThat(saved).isSameAs(existingRow);
        assertThat(saved.isDeleted()).isFalse();
    }

    @Test
    void grantPermissionRefusesAnAlreadyActivelyGrantedPermission() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "backoffice.merchant.view");
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, false);
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("backoffice.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));

        assertThatThrownBy(() -> roleService.grantPermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", admin))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("already has this permission");

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    // --- revokePermission ---

    @Test
    void revokePermissionRefusesALockedRole() {
        Role role = existingRole("BACKOFFICE_SUPER_ADMIN", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPER_ADMIN")).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> roleService.revokePermission("BACKOFFICE_SUPER_ADMIN", "backoffice.merchant.view", admin))
                .isInstanceOf(ForbiddenException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void revokePermissionRefusesWhenThereIsNoGrantRowAtAll() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "backoffice.merchant.view");
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("backoffice.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roleService.revokePermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", admin))
                .isInstanceOf(NotFoundException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void revokePermissionRefusesWhenTheOnlyRowIsAlreadySoftDeleted() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "backoffice.merchant.view");
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, true);
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("backoffice.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));

        assertThatThrownBy(() -> roleService.revokePermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", admin))
                .isInstanceOf(NotFoundException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    // --- revokePermission of backoffice.role.manage: the last-holder guardrail ---

    /** Stubs {@code role} actively holding {@code backoffice.role.manage} as row 99, and returns that row. */
    private RolePermission roleManageGrantOf(Role role) {
        Permission permission = permission(7L, Permissions.ROLE_MANAGE);
        role.setPermissions(new HashSet<>(Set.of(permission)));
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, false);
        when(roles.findByCodeAndDeletedFalse(role.getCode())).thenReturn(Optional.of(role));
        when(permissions.findByCode(Permissions.ROLE_MANAGE)).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));
        return existingRow;
    }

    /** After the tentative revoke, the only remaining live assignment granting {@code backoffice.role.manage}. */
    private void remainingHolder(long userAccountId, Long organisationId) {
        Role otherRole = existingRole("BACKOFFICE_OPS_LEAD", NOW.minusSeconds(60));
        otherRole.setId(43L);
        RoleAssignment assignment = new RoleAssignment();
        assignment.setRole(otherRole);
        assignment.setUserAccountId(userAccountId);
        assignment.setOrganisationId(organisationId);
        when(assignments.findActiveUserAssignmentsGranting(Permissions.ROLE_MANAGE)).thenReturn(List.of(assignment));
    }

    private void account(long id, String userType, AccountStatus status, boolean passwordChangeRequired) {
        UserAccount account = new UserAccount();
        account.setId(id);
        account.setUserType(userType);
        account.setStatus(status);
        account.setPasswordChangeRequired(passwordChangeRequired);
        when(accounts.findById(id)).thenReturn(Optional.of(account));
    }

    private void channelAccess(long userAccountId, String channel, ChannelAccessStatus status) {
        UserChannelAccess access = new UserChannelAccess();
        access.setUserAccountId(userAccountId);
        access.setChannel(channel);
        access.setStatus(status);
        when(channels.findByUserAccountIdAndChannel(userAccountId, channel)).thenReturn(Optional.of(access));
    }

    private void assertRevokeRefusedAndRolledBack(RolePermission existingRow) {
        assertThatThrownBy(() -> roleService.revokePermission("BACKOFFICE_SUPPORT_AGENT", Permissions.ROLE_MANAGE, admin))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("no active user able to manage roles");
        // The tentative soft-delete did happen; @Transactional rolls it back on the throw.
        verify(rolePermissions, times(1)).save(existingRow);
        verify(audit, times(0)).record(any());
    }

    @Test
    void revokePermissionOfRoleManageSucceedsWhenAnActiveBackOfficeUserStillHoldsItGlobally() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        RolePermission existingRow = roleManageGrantOf(role);
        remainingHolder(10L, null);
        account(10L, "STAFF", AccountStatus.ACTIVE, false);
        channelAccess(10L, "BACK_OFFICE", ChannelAccessStatus.ACTIVE);

        RoleCatalogueResponse result = roleService.revokePermission("BACKOFFICE_SUPPORT_AGENT", Permissions.ROLE_MANAGE, admin);

        assertThat(existingRow.isDeleted()).isTrue();
        verify(rolePermissions, times(1)).save(existingRow);
        assertThat(result.getPermissions()).doesNotContain(Permissions.ROLE_MANAGE);

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().getAction()).isEqualTo(AuditAction.ROLE_PERMISSION_REVOKED);
    }

    @Test
    void revokePermissionOfRoleManageCountsABackOfficeUserWithNoChannelRowAsAHolder() {
        // ActiveRoleAssignments.channelAllowed: a missing BACK_OFFICE row means "not blocked".
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        roleManageGrantOf(role);
        remainingHolder(10L, null);
        account(10L, "STAFF", AccountStatus.ACTIVE, false);

        RoleCatalogueResponse result = roleService.revokePermission("BACKOFFICE_SUPPORT_AGENT", Permissions.ROLE_MANAGE, admin);

        assertThat(result.getPermissions()).doesNotContain(Permissions.ROLE_MANAGE);
    }

    @Test
    void revokePermissionOfRoleManageRollsBackWhenNoAssignmentGrantsItAnyMore() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        RolePermission existingRow = roleManageGrantOf(role);
        when(assignments.findActiveUserAssignmentsGranting(Permissions.ROLE_MANAGE)).thenReturn(List.of());

        assertRevokeRefusedAndRolledBack(existingRow);
    }

    @Test
    void revokePermissionOfRoleManageRollsBackWhenTheOnlyRemainingHolderIsMerchantScoped() {
        // A merchant-scoped assignment only applies on /merchants/{id}/... routes, never on /roles.
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        RolePermission existingRow = roleManageGrantOf(role);
        remainingHolder(10L, 5L);
        account(10L, "STAFF", AccountStatus.ACTIVE, false);
        channelAccess(10L, "BACK_OFFICE", ChannelAccessStatus.ACTIVE);

        assertRevokeRefusedAndRolledBack(existingRow);
    }

    @Test
    void revokePermissionOfRoleManageRollsBackWhenTheOnlyRemainingHoldersBackOfficeChannelIsBlocked() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        RolePermission existingRow = roleManageGrantOf(role);
        remainingHolder(10L, null);
        account(10L, "STAFF", AccountStatus.ACTIVE, false);
        channelAccess(10L, "BACK_OFFICE", ChannelAccessStatus.BLOCKED);

        assertRevokeRefusedAndRolledBack(existingRow);
    }

    @Test
    void revokePermissionOfRoleManageRollsBackWhenTheOnlyRemainingHolderIsSuspended() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        RolePermission existingRow = roleManageGrantOf(role);
        remainingHolder(10L, null);
        account(10L, "STAFF", AccountStatus.SUSPENDED, false);

        assertRevokeRefusedAndRolledBack(existingRow);
    }

    @Test
    void revokePermissionOfRoleManageRollsBackWhenTheOnlyRemainingHolderMustStillChangeTheirPassword() {
        // ActiveRoleAssignments: roles apply only once the account has set its own password.
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        RolePermission existingRow = roleManageGrantOf(role);
        remainingHolder(10L, null);
        account(10L, "STAFF", AccountStatus.ACTIVE, true);

        assertRevokeRefusedAndRolledBack(existingRow);
    }

    @Test
    void revokePermissionOfRoleManageRollsBackWhenTheOnlyRemainingHoldersAccountIsGone() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        RolePermission existingRow = roleManageGrantOf(role);
        remainingHolder(10L, null);
        when(accounts.findById(10L)).thenReturn(Optional.empty());

        assertRevokeRefusedAndRolledBack(existingRow);
    }

    @Test
    void revokingADifferentPermissionNeverChecksTheRoleManageGuardrailEvenIfItWouldBeTheLastHolderOfThatPermission() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "backoffice.merchant.view");
        role.setPermissions(new HashSet<>(Set.of(permission)));
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, false);
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("backoffice.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));

        RoleCatalogueResponse result = roleService.revokePermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", admin);

        assertThat(existingRow.isDeleted()).isTrue();
        assertThat(result.getPermissions()).doesNotContain("backoffice.merchant.view");
        verify(assignments, times(0)).findActiveUserAssignmentsGranting(any());

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().getAction()).isEqualTo(AuditAction.ROLE_PERMISSION_REVOKED);
    }

    // --- MERCHANT-audience roles are read-only on every route ---

    @Test
    void createRoleRefusesAMerchantRoleCode() {
        when(roles.existsByCode("MERCHANT_AUDITOR")).thenReturn(false);

        assertThatThrownBy(() -> roleService.createRole(
                CreateRoleRequest.builder().code("MERCHANT_AUDITOR").name("Merchant auditor").build(), admin))
                .isInstanceOf(ValidationException.class);

        verify(roles, times(0)).save(any(Role.class));
        verify(audit, times(0)).record(any());
    }

    @Test
    void updateRoleRefusesAMerchantRole() {
        Role role = existingRole("MERCHANT_ADMIN", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("MERCHANT_ADMIN")).thenReturn(Optional.of(role));

        UpdateRoleRequest request = UpdateRoleRequest.builder()
                .name("Merchant administrator")
                .description("Should be refused.")
                .updatedAt(role.getUpdatedAt())
                .build();

        assertThatThrownBy(() -> roleService.updateRole("MERCHANT_ADMIN", request, admin))
                .isInstanceOf(ForbiddenException.class);

        verify(roles, times(0)).save(any(Role.class));
    }

    @Test
    void grantPermissionRefusesAMerchantRole() {
        Role role = existingRole("MERCHANT_ADMIN", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("MERCHANT_ADMIN")).thenReturn(Optional.of(role));
        when(permissions.findByCode(Permissions.ROLE_MANAGE)).thenReturn(Optional.of(permission(7L, Permissions.ROLE_MANAGE)));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roleService.grantPermission("MERCHANT_ADMIN", Permissions.ROLE_MANAGE, admin))
                .isInstanceOf(ForbiddenException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    @Test
    void revokePermissionRefusesAMerchantRole() {
        Role role = existingRole("MERCHANT_ADMIN", NOW.minusSeconds(60));
        Permission permission = permission(7L, "merchant.user.manage");
        when(roles.findByCodeAndDeletedFalse("MERCHANT_ADMIN")).thenReturn(Optional.of(role));
        when(permissions.findByCode("merchant.user.manage")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L))
                .thenReturn(Optional.of(rolePermissionRow(99L, role.getId(), 7L, false)));

        assertThatThrownBy(() -> roleService.revokePermission("MERCHANT_ADMIN", "merchant.user.manage", admin))
                .isInstanceOf(ForbiddenException.class);

        verify(rolePermissions, times(0)).save(any(RolePermission.class));
    }

    // --- role_permission.updated_at moves on every grant change ---

    @Test
    void grantPermissionStampsANewRowWithTheServiceClock() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("backoffice.merchant.view")).thenReturn(Optional.of(permission(7L, "backoffice.merchant.view")));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.empty());
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));

        roleService.grantPermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", admin);

        ArgumentCaptor<RolePermission> captor = ArgumentCaptor.forClass(RolePermission.class);
        verify(rolePermissions).save(captor.capture());
        assertThat(captor.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(captor.getValue().getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void grantPermissionMovesUpdatedAtWhenItUndeletesARow() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, true);
        Instant createdAt = existingRow.getCreatedAt();
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("backoffice.merchant.view")).thenReturn(Optional.of(permission(7L, "backoffice.merchant.view")));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));

        roleService.grantPermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", admin);

        assertThat(existingRow.getUpdatedAt()).isEqualTo(NOW);
        assertThat(existingRow.getCreatedAt()).isEqualTo(createdAt);
    }

    @Test
    void revokePermissionMovesUpdatedAtOnTheSoftDeletedRow() {
        Role role = existingRole("BACKOFFICE_SUPPORT_AGENT", NOW.minusSeconds(60));
        Permission permission = permission(7L, "backoffice.merchant.view");
        RolePermission existingRow = rolePermissionRow(99L, role.getId(), 7L, false);
        when(roles.findByCodeAndDeletedFalse("BACKOFFICE_SUPPORT_AGENT")).thenReturn(Optional.of(role));
        when(permissions.findByCode("backoffice.merchant.view")).thenReturn(Optional.of(permission));
        when(rolePermissions.findByRoleIdAndPermissionId(role.getId(), 7L)).thenReturn(Optional.of(existingRow));
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(call -> call.getArgument(0));

        roleService.revokePermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", admin);

        assertThat(existingRow.isDeleted()).isTrue();
        assertThat(existingRow.getUpdatedAt()).isEqualTo(NOW);
    }
}
