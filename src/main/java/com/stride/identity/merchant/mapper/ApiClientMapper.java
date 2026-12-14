package com.stride.identity.merchant.mapper;

import com.stride.identity.merchant.dto.ApiClientResponse;

import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.merchant.model.ApiClientCredentials;
import com.stride.identity.merchant.model.ApiClientSettings;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.platform.reference.StatusCodes;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Converts API client records: a create request into a new {@code api_client} row, and a row into
 * the response DTO. Pure conversion: no repository calls, no business rules.
 */
@Component
public class ApiClientMapper {

    public ApiClient toNewApiClient(final long merchantId, final ApiClientSettings settings,
                                    final ApiClientCredentials credentials, final Instant now) {
        ApiClient client = new ApiClient();
        client.setClientType(MerchantCodes.MERCHANT_ROLE);
        client.setOrganisationId(merchantId);
        client.setName(settings.getName());
        client.setEnvironment(settings.getEnvironment());
        client.setClientId(credentials.getClientId());
        client.setClientSecretHash(credentials.getSecretHash());
        client.setAccessTokenTtlSeconds(settings.getAccessTokenTtlSeconds());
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
    public ApiClientResponse toClientResponse(final ApiClient client, final List<String> roleCodes) {
        return ApiClientResponse.builder()
                .id(client.getId())
                .name(client.getName())
                .environment(client.getEnvironment())
                .clientId(client.getClientId())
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
}
