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
import com.stride.identity.shared.exception.ValidationException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RoleServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-28T09:00:00Z");
    private final AccessSession admin = new AccessSession(PrincipalType.USER, 1L, "family");

    private RoleRepository roles;
    private AuditWriter audit;
    private RoleService roleService;

    @BeforeEach
    void setUp() {
        roles = mock(RoleRepository.class);
        audit = mock(AuditWriter.class);
        roleService = new RoleService(roles, audit, Clock.fixed(NOW, ZoneOffset.UTC));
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
}
