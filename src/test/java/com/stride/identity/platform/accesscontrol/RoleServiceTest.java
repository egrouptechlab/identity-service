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
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import com.stride.identity.shared.exception.ValidationException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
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
}
