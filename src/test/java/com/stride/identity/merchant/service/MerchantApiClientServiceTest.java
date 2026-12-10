package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.ApiClientCreateRequest;
import com.stride.identity.merchant.dto.ApiClientResponse;
import com.stride.identity.merchant.dto.ApiClientStatusRequest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.merchant.mapper.ApiClientMapper;
import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.account.ApiClientRepository;
import com.stride.identity.platform.account.ApiClientSessionControl;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.security.AccessSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MerchantApiClientServiceTest {
    @Mock ApiClientRepository clients;
    @Mock RoleRepository roles;
    @Mock RoleAssignmentRepository assignments;
    @Mock OrganisationRepository organisations;
    @Mock OrganisationProductRepository organisationProducts;
    @Mock PasswordEncoder encoder;
    @Mock AuditWriter audit;
    @Mock ApiClientSessionControl clientSessions;
    MerchantApiClientService service;
    AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 7, "family");

    @BeforeEach
    void setUp() {
        service = new MerchantApiClientService(clients, roles, assignments, new MerchantLookup(organisations), organisationProducts,
                encoder, new ApiClientMapper(), audit, Clock.systemUTC(), clientSessions);
    }

    @Test
    void liveClientRequiresAnActiveFeatureBeforeCreatingSecret() {
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        when(organisationProducts.findByOrganisationIdInAndDeletedFalse(List.of(12L))).thenReturn(List.of());
        var request = new ApiClientCreateRequest("ERP", "LIVE", 3600, List.of("MERCHANT_MAKER"));

        assertThatThrownBy(() -> service.create(12, request, actor))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrorCode()).isEqualTo(ErrorCode.LIVE_NOT_ALLOWED));
        verifyNoInteractions(encoder, audit);
        verify(clients, never()).save(any());
    }

    @Test
    void revokedClientCannotBeRotated() {
        Instant version = Instant.parse("2026-03-10T09:00:00Z");
        ApiClient client = new ApiClient();
        client.setUpdatedAt(version);
        client.setStatus("REVOKED");
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        when(clients.findByIdAndOrganisationIdAndDeletedFalse(4L, 12L)).thenReturn(Optional.of(client));

        assertThatThrownBy(() -> service.rotate(12, 4, actor))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(encoder, audit);
    }

    @Test
    void suspendingAClientRevokesItsExistingAccessTokens() {
        ApiClient client = new ApiClient();
        client.setId(4L);
        client.setOrganisationId(12L);
        client.setStatus("ACTIVE");
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        when(clients.findByIdAndOrganisationIdAndDeletedFalse(4L, 12L)).thenReturn(Optional.of(client));
        when(assignments.findByApiClientIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(4L, 12L)).thenReturn(List.of());

        service.changeStatus(12, 4, new ApiClientStatusRequest("SUSPEND", "Merchant requested suspension."), actor);

        verify(clientSessions).endAllSessions(4L);
        assertThat(client.getStatus()).isEqualTo("SUSPENDED");
    }

    @Test
    void clientResponseKeepsSnakeCaseAfterUsingBuilder() throws Exception {
        var client = ApiClientResponse.builder()
                .clientId("sandbox_m12_abcd").accessTokenTtlSeconds(3600)
                .roles(List.of("MERCHANT_VIEWER")).build();

        String body = new ObjectMapper().findAndRegisterModules().writeValueAsString(client);

        assertThat(body).contains("\"client_id\":\"sandbox_m12_abcd\"",
                "\"access_token_ttl_seconds\":3600");
        assertThat(body).doesNotContain("allowed_ips");
    }
}
