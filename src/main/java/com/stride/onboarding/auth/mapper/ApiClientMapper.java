package com.stride.onboarding.auth.mapper;

import com.stride.onboarding.auth.dto.ApiClientDtos;
import com.stride.onboarding.auth.model.ApiClient;
import com.stride.onboarding.auth.model.Role;
import com.stride.onboarding.auth.model.RoleAssignment;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.shared.model.StatusCodes;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Converts API client records: a create request into a new {@code api_client} row, and a row into
 * the response DTO. Pure conversion: no repository calls, no business rules.
 */
@Component
public class ApiClientMapper {

    /**
     * @param clientId   the generated public client id
     * @param secretHash the bcrypt hash of the generated secret; the secret itself is never stored
     */
    public ApiClient toNewApiClient(final long merchantId, final ApiClientDtos.Create request, final String name,
                                    final String clientId, final String secretHash, final int accessTokenTtlSeconds,
                                    final Instant now) {
        ApiClient client = new ApiClient();
        client.setClientType(MerchantCodes.MERCHANT_ROLE);
        client.setOrganisationId(merchantId);
        client.setName(name);
        client.setEnvironment(request.environment());
        client.setClientId(clientId);
        client.setClientSecretHash(secretHash);
        client.setAllowedIps(request.allowedIps() == null ? List.of() : List.copyOf(request.allowedIps()));
        client.setAccessTokenTtlSeconds(accessTokenTtlSeconds);
        client.setStatus(StatusCodes.ACTIVE);
        client.setCreatedAt(now);
        client.setUpdatedAt(now);
        return client;
    }

    /** A role assignment giving the client one role at its merchant. */
    public RoleAssignment toNewRoleAssignment(final ApiClient client, final Role role) {
        RoleAssignment assignment = new RoleAssignment();
        assignment.setRole(role);
        assignment.setApiClientId(client.getId());
        assignment.setOrganisationId(client.getOrganisationId());
        return assignment;
    }

    /** @param roleCodes the client's current role codes */
    public ApiClientDtos.Client toClientDto(final ApiClient client, final List<String> roleCodes) {
        return ApiClientDtos.Client.builder()
                .id(client.getId())
                .name(client.getName())
                .environment(client.getEnvironment())
                .clientId(client.getClientId())
                .allowedIps(client.getAllowedIps() == null ? List.of() : client.getAllowedIps())
                .accessTokenTtlSeconds(client.getAccessTokenTtlSeconds())
                .roles(roleCodes)
                .status(client.getStatus())
                .statusDescription(client.getStatusDescription())
                .previousSecretExpiresAt(client.getPreviousSecretExpiresAt())
                .lastUsedAt(client.getLastUsedAt())
                .createdAt(client.getCreatedAt())
                .updatedAt(client.getUpdatedAt())
                .build();
    }

    public ApiClientDtos.RoleOption toRoleOptionDto(final Role role) {
        return new ApiClientDtos.RoleOption(role.getCode(), role.getName(), role.getDescription());
    }
}
