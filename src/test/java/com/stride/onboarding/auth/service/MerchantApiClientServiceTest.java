package com.stride.onboarding.auth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.onboarding.auth.dto.ApiClientDtos;
import com.stride.onboarding.auth.mapper.ApiClientMapper;
import com.stride.onboarding.auth.model.ApiClient;
import com.stride.onboarding.auth.repository.*;
import com.stride.onboarding.merchant.model.Organisation;
import com.stride.onboarding.merchant.repository.*;
import com.stride.onboarding.merchant.service.MerchantLookup;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.exception.ErrorCode;
import com.stride.onboarding.shared.exception.ValidationException;
import com.stride.onboarding.shared.dto.AccessSession;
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
    MerchantApiClientService service;
    AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 7, "family");

    @BeforeEach
    void setUp() {
        service = new MerchantApiClientService(clients, roles, assignments, new MerchantLookup(organisations), organisationProducts,
                encoder, new ApiClientMapper(), audit, Clock.systemUTC());
    }

    @Test
    void liveClientRequiresAnActiveFeatureBeforeCreatingSecret() {
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        when(organisationProducts.findActiveByOrganisationIdIn(List.of(12L))).thenReturn(List.of());
        var request = new ApiClientDtos.Create("ERP", "LIVE", List.of(), 3600, List.of("MERCHANT_MAKER"));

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
    void clientResponseKeepsSnakeCaseAfterUsingBuilder() throws Exception {
        var client = ApiClientDtos.Client.builder()
                .clientId("sandbox_m12_abcd").accessTokenTtlSeconds(3600)
                .allowedIps(List.of()).roles(List.of("MERCHANT_VIEWER")).build();

        String body = new ObjectMapper().findAndRegisterModules().writeValueAsString(client);

        assertThat(body).contains("\"client_id\":\"sandbox_m12_abcd\"",
                "\"access_token_ttl_seconds\":3600");
    }
}
