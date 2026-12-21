package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.ClientAccessTokenResponse;
import com.stride.identity.auth.dto.ClientCredentialsRequest;
import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.platform.account.ApiClientRepository;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.UnauthorizedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClientCredentialServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-10T08:00:00Z");
    @Mock ApiClientRepository clients;
    @Mock OrganisationRepository organisations;
    @Mock OrganisationProductRepository products;
    @Mock RoleAssignmentRepository assignments;
    @Mock PasswordEncoder encoder;
    @Mock SignInLockout lockout;
    @Mock SessionService sessions;

    ClientCredentialService service;

    @BeforeEach
    void setUp() {
        var properties = new AuthProperties();
        properties.setClientEnvironment("SANDBOX");
        service = new ClientCredentialService(clients, organisations, products, assignments, encoder, lockout, sessions,
                Clock.fixed(NOW, ZoneOffset.UTC), properties);
    }

    private ApiClient activeSandboxClient() {
        var client = new ApiClient();
        client.setId(9L);
        client.setOrganisationId(12L);
        client.setClientId("sandbox_m12_abc");
        client.setClientSecretHash("current-hash");
        client.setEnvironment("SANDBOX");
        client.setStatus("ACTIVE");
        client.setAccessTokenTtlSeconds(3600);
        var merchant = new Organisation();
        lenient().when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(merchant));
        return client;
    }

    @Test
    void exchangesAnActiveClientSecretForAnAccessOnlyToken() {
        var client = activeSandboxClient();
        when(clients.findByClientIdAndDeletedFalse(client.getClientId())).thenReturn(Optional.of(client));
        when(lockout.subjectForIdentifier("client:" + client.getClientId())).thenReturn("subject");
        when(encoder.matches("secret", "current-hash")).thenReturn(true);
        var role = mock(Role.class);
        when(role.getCode()).thenReturn("MERCHANT_MAKER");
        var assignment = new RoleAssignment();
        assignment.setRole(role);
        when(assignments.findActiveByApiClientIdAndOrganisationId(9L, 12L)).thenReturn(List.of(assignment));
        var token = new ClientAccessTokenResponse("opaque", NOW.plusSeconds(3600), "Bearer");
        when(sessions.openClientSession(9L, Duration.ofHours(1))).thenReturn(token);

        assertThat(service.exchange(ClientCredentialsRequest.builder().clientId(client.getClientId()).clientSecret("secret").build()))
                .isEqualTo(token);
        verify(clients).markUsed(9L, NOW);
        // A full-row save would write back the status read before the exchange and undo a concurrent suspension.
        verify(clients, org.mockito.Mockito.never()).save(org.mockito.ArgumentMatchers.any());
        assertThat(client.getLastUsedAt()).isNull();
    }

    @Test
    void rejectsAnExpiredPreviousSecret() {
        var client = activeSandboxClient();
        client.setPreviousSecretHash("old-hash");
        client.setPreviousSecretExpiresAt(NOW.minusSeconds(1));
        when(clients.findByClientIdAndDeletedFalse(client.getClientId())).thenReturn(Optional.of(client));
        when(lockout.subjectForIdentifier("client:" + client.getClientId())).thenReturn("subject");
        when(lockout.recordFailure("subject")).thenReturn(new ForbiddenException("Invalid credentials."));

        assertThatThrownBy(() -> service.exchange(ClientCredentialsRequest.builder().clientId(client.getClientId()).clientSecret("old").build()))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(sessions);
    }

    @Test
    void currentGrantsAreScopedToTheClientsMerchant() {
        var client = activeSandboxClient();
        when(clients.findById(9L)).thenReturn(Optional.of(client));
        var role = mock(Role.class);
        when(role.getCode()).thenReturn("MERCHANT_MAKER");
        var assignment = new RoleAssignment();
        assignment.setRole(role);
        when(assignments.findActiveByApiClientIdAndOrganisationId(9L, 12L)).thenReturn(List.of(assignment));

        var snapshot = service.snapshotFor(9L);
        assertThat(snapshot.getRoles()).containsExactly("MERCHANT_MAKER");
        assertThat(snapshot.getGrants().getOrganisationId()).isEqualTo(12L);
        assertThat(snapshot.getGrants().getRoleGrants()).hasSize(1);
    }

    @Test
    void revokedClientCannotGetPeerGrants() {
        var client = new ApiClient();
        client.setStatus("REVOKED");
        when(clients.findById(9L)).thenReturn(Optional.of(client));

        assertThatThrownBy(() -> service.snapshotFor(9L)).isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(assignments);
    }

    @Test
    void aClientFromAnotherEnvironmentCannotGetPeerGrants() {
        var client = new ApiClient();
        client.setStatus("ACTIVE");
        client.setEnvironment("LIVE");
        client.setOrganisationId(12L);
        when(clients.findById(9L)).thenReturn(Optional.of(client));

        assertThatThrownBy(() -> service.snapshotFor(9L)).isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(assignments, organisations);
    }

    @Test
    void anUnexpectedRoleCannotBecomeAClientGrant() {
        var client = activeSandboxClient();
        when(clients.findById(9L)).thenReturn(Optional.of(client));
        var role = mock(Role.class);
        when(role.getCode()).thenReturn("MERCHANT_ADMIN");
        var assignment = new RoleAssignment();
        assignment.setRole(role);
        when(assignments.findActiveByApiClientIdAndOrganisationId(9L, 12L)).thenReturn(List.of(assignment));

        assertThatThrownBy(() -> service.snapshotFor(9L)).isInstanceOf(UnauthorizedException.class);
    }
}
