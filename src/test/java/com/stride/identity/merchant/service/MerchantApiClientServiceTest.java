package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.ApiClientCreateRequest;
import com.stride.identity.platform.reference.ApiClientStatus;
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
import com.stride.identity.platform.security.PrincipalType;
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
    @Mock
    ApiClientRepository clients;
    @Mock
    RoleRepository roles;
    @Mock
    RoleAssignmentRepository assignments;
    @Mock
    OrganisationRepository organisations;
    @Mock
    OrganisationProductRepository organisationProducts;
    @Mock
    PasswordEncoder encoder;
    @Mock
    AuditWriter audit;
    @Mock
    ApiClientSessionControl clientSessions;
    MerchantApiClientService service;
    AccessSession actor = new AccessSession(PrincipalType.USER, 7, "family");

    @BeforeEach
    void setUp() {
        service = new MerchantApiClientService(clients, roles, assignments, new MerchantLookup(organisations), organisationProducts,
                encoder, new ApiClientMapper(), audit, Clock.systemUTC(), clientSessions);
    }

    @Test
    void liveClientRequiresAnActiveFeatureBeforeCreatingSecret() {
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        when(organisationProducts.findByOrganisationIdInAndDeletedFalse(List.of(12L))).thenReturn(List.of());
        var request = ApiClientCreateRequest.builder().name("ERP").environment("LIVE").accessTokenTtlSeconds(3600).roles(List.of("MERCHANT_MAKER")).build();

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
        client.setStatus(ApiClientStatus.REVOKED);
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
        client.setStatus(ApiClientStatus.ACTIVE);
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        when(clients.findByIdAndOrganisationIdAndDeletedFalse(4L, 12L)).thenReturn(Optional.of(client));
        when(assignments.findActiveByApiClientIdAndOrganisationId(4L, 12L)).thenReturn(List.of());

        service.changeStatus(12, 4, new ApiClientStatusRequest("SUSPEND", "Merchant requested suspension."), actor);

        verify(clientSessions).endAllSessions(4L);
        assertThat(client.getStatus()).isEqualTo(ApiClientStatus.SUSPENDED);
    }

    @Test
    void clientResponseUsesCamelCaseAfterUsingBuilder() throws Exception {
        var client = ApiClientResponse.builder()
                .clientKey("sandbox_m12_abcd").accessTokenTtlSeconds(3600)
                .roles(List.of("MERCHANT_VIEWER")).build();

        String body = new ObjectMapper().findAndRegisterModules().writeValueAsString(client);

        assertThat(body).contains("\"clientKey\":\"sandbox_m12_abcd\"", "\"accessTokenTtlSeconds\":3600");
        assertThat(body).doesNotContain("allowed_ips");
    }

    @Test
    void listPagesInSqlAndTotalsEveryStatusFromOneQuery() {
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        when(clients.findAll(org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<ApiClient>>any(), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(apiClient("ACTIVE", "LIVE")), org.springframework.data.domain.PageRequest.of(0, 25), 1));
        when(clients.countByStatus(12L)).thenReturn(List.of(statusCount("ACTIVE", 2), statusCount("REVOKED", 1)));

        var result = service.list(12L, com.stride.identity.merchant.dto.ApiClientListFilter.builder()
                .status("ACTIVE").environment("LIVE").build());

        assertThat(result.getItems()).singleElement().satisfies(client -> assertThat(client.getEnvironment()).isEqualTo("LIVE"));
        assertThat(result.getTotalItems()).isEqualTo(1);
        assertThat(result.getTotals()).containsEntry("ACTIVE", 2L).containsEntry("REVOKED", 1L);
        var pageable = org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        verify(clients).findAll(org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<ApiClient>>any(), pageable.capture());
        assertThat(pageable.getValue().getSort()).isEqualTo(org.springframework.data.domain.Sort.by("createdAt", "id").descending());
        verify(clients, never()).findByOrganisationIdAndDeletedFalseOrderByCreatedAtDesc(12L);
        verify(assignments).findActiveByApiClientIdInAndOrganisationId(org.mockito.ArgumentMatchers.anyCollection(), org.mockito.ArgumentMatchers.eq(12L));
        verify(assignments, never()).findActiveByApiClientIdAndOrganisationId(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong());
    }

    private static com.stride.identity.shared.dto.StatusCount statusCount(String status, long total) {
        return new com.stride.identity.shared.dto.StatusCount() {
            public Enum<?> getStatus() { return ApiClientStatus.valueOf(status); }
            public long getTotal() { return total; }
        };
    }

    private static ApiClient apiClient(String status, String environment) {
        ApiClient client = new ApiClient();
        client.setOrganisationId(12L);
        client.setStatus(ApiClientStatus.valueOf(status));
        client.setEnvironment(environment);
        return client;
    }
}
