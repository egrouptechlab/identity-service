package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.ClientAccessTokenResponse;
import com.stride.identity.platform.reference.ApiClientStatus;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.stride.identity.platform.reference.OrganisationProductStatus;
import com.stride.identity.auth.dto.ClientCredentialsRequest;
import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.platform.account.ApiClientRepository;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.reference.Product;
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
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClientCredentialServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-10T08:00:00Z");
    @Mock
    ApiClientRepository clients;
    @Mock
    OrganisationRepository organisations;
    @Mock
    OrganisationProductRepository products;
    @Mock
    RoleAssignmentRepository assignments;
    @Mock
    PasswordEncoder encoder;
    @Mock
    SignInLockout lockout;
    @Mock
    SessionService sessions;

    ClientCredentialService service;

    @BeforeEach
    void setUp() {
        var properties = new AuthProperties();
        properties.setClientEnvironment("SANDBOX");
        service = new ClientCredentialService(clients, organisations, products, assignments, encoder, lockout, sessions, Clock.fixed(NOW, ZoneOffset.UTC), properties);
    }

    private ApiClient activeSandboxClient() {
        var client = new ApiClient();
        client.setId(9L);
        client.setOrganisationId(12L);
        client.setClientKey("sandbox_m12_abc");
        client.setClientSecretHash("current-hash");
        client.setEnvironment("SANDBOX");
        client.setStatus(ApiClientStatus.ACTIVE);
        client.setAccessTokenTtlSeconds(3600);
        var merchant = new Organisation();
        lenient().when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(merchant));
        return client;
    }

    @Test
    void exchangesAnActiveClientSecretForAnAccessOnlyToken() {
        var client = activeSandboxClient();
        when(clients.findByClientKeyAndDeletedFalse(client.getClientKey())).thenReturn(Optional.of(client));
        when(lockout.subjectForIdentifier("client:" + client.getClientKey())).thenReturn("subject");
        when(encoder.matches("secret", "current-hash")).thenReturn(true);
        var role = mock(Role.class);
        when(role.getCode()).thenReturn("MERCHANT_MAKER");
        var assignment = new RoleAssignment();
        assignment.setRole(role);
        when(assignments.findActiveByApiClientIdAndOrganisationId(9L, 12L)).thenReturn(List.of(assignment));
        var token = new ClientAccessTokenResponse("opaque", NOW.plusSeconds(3600), "Bearer");
        when(sessions.openClientSession(9L, Duration.ofHours(1))).thenReturn(token);

        assertThat(service.issueAccessToken(ClientCredentialsRequest.builder().clientKey(client.getClientKey()).clientSecret("secret").build()))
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
        when(clients.findByClientKeyAndDeletedFalse(client.getClientKey())).thenReturn(Optional.of(client));
        when(lockout.subjectForIdentifier("client:" + client.getClientKey())).thenReturn("subject");
        when(lockout.recordFailure("subject")).thenReturn(UnauthorizedException.invalidCredentials());

        assertThatThrownBy(() -> service.issueAccessToken(ClientCredentialsRequest.builder().clientKey(client.getClientKey()).clientSecret("old").build()))
                .isInstanceOf(UnauthorizedException.class);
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

        var snapshot = service.resolveGrants(9L);
        assertThat(snapshot.getRoles()).containsExactly("MERCHANT_MAKER");
        assertThat(snapshot.getGrants().getOrganisationId()).isEqualTo(12L);
        assertThat(snapshot.getGrants().getRoleGrants()).hasSize(1);
    }

    @Test
    void revokedClientCannotGetPeerGrants() {
        var client = new ApiClient();
        client.setStatus(ApiClientStatus.REVOKED);
        when(clients.findById(9L)).thenReturn(Optional.of(client));

        assertThatThrownBy(() -> service.resolveGrants(9L)).isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(assignments);
    }

    @Test
    void aClientFromAnotherEnvironmentCannotGetPeerGrants() {
        var client = new ApiClient();
        client.setStatus(ApiClientStatus.ACTIVE);
        client.setEnvironment("LIVE");
        client.setOrganisationId(12L);
        when(clients.findById(9L)).thenReturn(Optional.of(client));

        assertThatThrownBy(() -> service.resolveGrants(9L)).isInstanceOf(UnauthorizedException.class);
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

        assertThatThrownBy(() -> service.resolveGrants(9L)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void acceptsThePreviousSecretUntilItsGracePeriodEnds() {
        var client = activeSandboxClient();
        client.setPreviousSecretHash("old-hash");
        client.setPreviousSecretExpiresAt(NOW.plusSeconds(1));
        when(clients.findByClientKeyAndDeletedFalse(client.getClientKey())).thenReturn(Optional.of(client));
        when(encoder.matches("old", "current-hash")).thenReturn(false);
        when(encoder.matches("old", "old-hash")).thenReturn(true);
        givenRole("MERCHANT_VIEWER");
        var token = new ClientAccessTokenResponse("opaque", NOW.plusSeconds(3600), "Bearer");
        when(sessions.openClientSession(9L, Duration.ofHours(1))).thenReturn(token);

        assertThat(service.issueAccessToken(ClientCredentialsRequest.builder().clientKey(client.getClientKey()).clientSecret("old").build()))
                .isEqualTo(token);
    }

    @Test
    void anUnknownClientStillCostsOneHashComparison() {
        when(clients.findByClientKeyAndDeletedFalse("ghost")).thenReturn(Optional.empty());
        when(lockout.subjectForIdentifier("client:ghost")).thenReturn("subject");
        when(lockout.recordFailure("subject")).thenReturn(UnauthorizedException.invalidCredentials());

        assertThatThrownBy(() -> service.issueAccessToken(ClientCredentialsRequest.builder().clientKey("ghost").clientSecret("any").build()))
                .isInstanceOf(UnauthorizedException.class);
        verify(encoder).matches("any", TimingSafeHash.NO_MATCH);
        verifyNoInteractions(sessions);
    }

    @Test
    void aLiveClientNeedsAnActiveMerchantWithApprovedKybAndAnActiveFeature() {
        assertThat(liveClientIsAccepted("ACTIVE", "ACTIVE", "ACTIVE")).isTrue();
        assertThat(liveClientIsAccepted("SUSPENDED", "ACTIVE", "ACTIVE")).isFalse();
        assertThat(liveClientIsAccepted("ACTIVE", "PENDING", "ACTIVE")).isFalse();
        assertThat(liveClientIsAccepted("ACTIVE", "ACTIVE", "SUSPENDED")).isFalse();
    }

    private boolean liveClientIsAccepted(String merchantStatus, String kybStatus, String featureStatus) {
        var properties = new AuthProperties();
        properties.setClientEnvironment("LIVE");
        var liveService = new ClientCredentialService(clients, organisations, products, assignments, encoder, lockout, sessions, Clock.fixed(NOW, ZoneOffset.UTC), properties);
        var client = activeSandboxClient();
        client.setEnvironment("LIVE");
        var merchant = new Organisation();
        merchant.setStatus(OrganisationStatus.valueOf(merchantStatus));
        when(clients.findById(9L)).thenReturn(Optional.of(client));
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(merchant));
        lenient().when(products.findByOrganisationIdInAndDeletedFalse(List.of(12L)))
                .thenReturn(List.of(merchantProduct("psp", kybStatus), merchantProduct("PSP_COLLECTION", featureStatus)));
        givenRole("MERCHANT_MAKER");
        try {
            return !liveService.resolveGrants(9L).getRoles().isEmpty();
        } catch (UnauthorizedException refused) {
            return false;
        }
    }

    private void givenRole(String code) {
        var role = mock(Role.class);
        lenient().when(role.getCode()).thenReturn(code);
        var assignment = new RoleAssignment();
        assignment.setRole(role);
        lenient().when(assignments.findActiveByApiClientIdAndOrganisationId(9L, 12L)).thenReturn(List.of(assignment));
    }

    private static OrganisationProduct merchantProduct(String code, String status) {
        var product = new Product();
        ReflectionTestUtils.setField(product, "code", code);
        var merchantProduct = new OrganisationProduct();
        merchantProduct.setProduct(product);
        merchantProduct.setStatus(OrganisationProductStatus.valueOf(status));
        return merchantProduct;
    }
}
