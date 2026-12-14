package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.ApiClientCredentials;
import com.stride.identity.merchant.model.ApiClientSettings;
import com.stride.identity.merchant.dto.ApiClientListFilter;
import com.stride.identity.merchant.repository.ApiClientSpecifications;
import com.stride.identity.shared.dto.StatusCount;
import org.springframework.data.domain.Page;
import com.stride.identity.merchant.model.MerchantFeature;

import com.stride.identity.merchant.dto.ApiClientCreateRequest;
import com.stride.identity.merchant.dto.ApiClientListResponse;
import com.stride.identity.merchant.dto.ApiClientResponse;
import com.stride.identity.merchant.dto.ApiClientSecretResponse;
import com.stride.identity.merchant.dto.ApiClientStatusRequest;
import com.stride.identity.merchant.dto.ApiClientUpdateRequest;
import com.stride.identity.merchant.dto.RoleOptionResponse;

import com.stride.identity.merchant.mapper.ApiClientMapper;
import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.merchant.model.MerchantAccessCodes;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.merchant.model.StatusAction;
import com.stride.identity.platform.account.ApiClientRepository;
import com.stride.identity.platform.account.ApiClientSessionControl;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditFields;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.validation.ReasonValidator;
import java.time.Clock;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A merchant's API clients (ONB-10). Only a bcrypt hash of a client secret is stored; the secret
 * itself appears once, in the create or rotate response.
 */
@Service
@RequiredArgsConstructor
public class MerchantApiClientService {

    static final int DEFAULT_TOKEN_TTL_SECONDS = 3600;
    static final int MIN_TOKEN_TTL_SECONDS = 300;
    static final int MAX_TOKEN_TTL_SECONDS = 86_400;
    static final int MAX_NAME_LENGTH = 100;
    /** After a rotation the old secret keeps working this long, so callers can switch over. */
    static final Duration PREVIOUS_SECRET_GRACE = Duration.ofDays(1);
    private static final int SECRET_BYTES = 32;
    private static final int CLIENT_ID_SUFFIX_BYTES = 8;
    private static final String CLIENT_NOT_FOUND = "API client not found.";

    static final String DEFAULT_SORT = "created_at:desc";
    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            "created_at", "createdAt",
            "name", "name",
            "status", "status");

    private final ApiClientRepository apiClientRepository;
    private final RoleRepository roleRepository;
    private final RoleAssignmentRepository roleAssignmentRepository;
    private final MerchantLookup merchantLookup;
    private final OrganisationProductRepository organisationProductRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApiClientMapper apiClientMapper;
    private final AuditWriter auditWriter;
    private final Clock clock;
    private final ApiClientSessionControl clientSessions;

    @Transactional(readOnly = true)
    public ApiClientListResponse list(final long merchantId) {
        return list(merchantId, ApiClientListFilter.builder().build());
    }

    /** One page of the merchant's clients, filtered and sorted in SQL, with totals by status over all of them. */
    @Transactional(readOnly = true)
    public ApiClientListResponse list(final long merchantId, final ApiClientListFilter filter) {
        merchantLookup.require(merchantId);
        filter.validate();
        Page<ApiClient> page = apiClientRepository.findAll(ApiClientSpecifications.forMerchant(merchantId, filter),
                filter.pageable(SORT_PROPERTIES, DEFAULT_SORT));
        return ApiClientListResponse.builder()
                .items(toResponses(merchantId, page.getContent()))
                .page(filter.getPage())
                .pageSize(filter.getPageSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .totals(StatusCount.toTotals(apiClientRepository.countByStatus(merchantId)))
                .roles(roleOptions())
                .build();
    }

    @Transactional
    public ApiClientSecretResponse create(final long merchantId, final ApiClientCreateRequest request, final AccessSession actor) {
        merchantLookup.require(merchantId);
        validateEnvironment(merchantId, request.getEnvironment());
        int tokenTtl = request.getAccessTokenTtlSeconds() == null ? DEFAULT_TOKEN_TTL_SECONDS : request.getAccessTokenTtlSeconds();
        validateTokenTtl(tokenTtl);
        List<Role> roles = resolveRoles(request.getRoles());

        String secret = RandomTokens.urlSafe(SECRET_BYTES);
        ApiClientSettings settings = new ApiClientSettings(validName(request.getName()), request.getEnvironment(), tokenTtl);
        ApiClientCredentials credentials = new ApiClientCredentials(newClientId(request.getEnvironment(), merchantId),
                passwordEncoder.encode(secret));
        ApiClient client = apiClientRepository.saveAndFlush(
                apiClientMapper.toNewApiClient(merchantId, settings, credentials, DbTime.now(clock)));
        replaceRoles(client, roles);
        recordAudit(AuditAction.API_CLIENT_CREATED, client, null, actor);
        return new ApiClientSecretResponse(toResponse(client), secret);
    }

    @Transactional
    public ApiClientResponse update(final long merchantId, final long clientId, final ApiClientUpdateRequest request,
                                      final AccessSession actor) {
        ApiClient client = requireEditableClient(merchantId, clientId);
        if (request.name() != null) {
            client.setName(validName(request.name()));
        }
        if (request.accessTokenTtlSeconds() != null) {
            validateTokenTtl(request.accessTokenTtlSeconds());
            client.setAccessTokenTtlSeconds(request.accessTokenTtlSeconds());
        }
        if (request.roles() != null) {
            replaceRoles(client, resolveRoles(request.roles()));
        }
        markUpdatedAndSave(client);
        recordAudit(AuditAction.API_CLIENT_CHANGED, client, null, actor);
        return toResponse(client);
    }

    /** Issues a new secret. The old one keeps working for {@link #PREVIOUS_SECRET_GRACE}. */
    @Transactional
    public ApiClientSecretResponse rotate(final long merchantId, final long clientId, final AccessSession actor) {
        ApiClient client = requireEditableClient(merchantId, clientId);
        String secret = RandomTokens.urlSafe(SECRET_BYTES);
        client.setPreviousSecretHash(client.getClientSecretHash());
        client.setPreviousSecretExpiresAt(DbTime.now(clock).plus(PREVIOUS_SECRET_GRACE));
        client.setClientSecretHash(passwordEncoder.encode(secret));
        markUpdatedAndSave(client);
        clientSessions.endAllSessions(clientId);
        recordAudit(AuditAction.API_CLIENT_SECRET_ROTATED, client, null, actor);
        return new ApiClientSecretResponse(toResponse(client), secret);
    }

    @Transactional
    public ApiClientResponse changeStatus(final long merchantId, final long clientId, final ApiClientStatusRequest request,
                                            final AccessSession actor) {
        ApiClient client = requireEditableClient(merchantId, clientId);
        StatusAction action = StatusAction.parse(request.action(), StatusAction.SUSPEND, StatusAction.REACTIVATE, StatusAction.REVOKE);
        String reason = action.needsReason() ? ReasonValidator.requireReason("reason", request.reason()) : null;
        if (action == StatusAction.REACTIVATE && MerchantAccessCodes.LIVE.equals(client.getEnvironment())) {
            requireActiveFeature(merchantId);
        }

        String oldStatus = client.getStatus();
        client.setStatus(action.resultingStatus());
        client.setStatusDescription(reason);
        markUpdatedAndSave(client);
        if (action != StatusAction.REACTIVATE) {
            clientSessions.endAllSessions(clientId);
        }
        recordAudit(auditActionFor(action), client, oldStatus, actor);
        return toResponse(client);
    }

    /** e.g. {@code live_m12_9f2c4a1b0d3e5f67}: environment, merchant id and a random suffix. */
    private static String newClientId(final String environment, final long merchantId) {
        return environment.toLowerCase(Locale.ROOT) + "_m" + merchantId + "_" + RandomTokens.hex(CLIENT_ID_SUFFIX_BYTES);
    }

    /** Loads the client for a change: it must belong to the merchant and not be revoked. */
    private ApiClient requireEditableClient(final long merchantId, final long clientId) {
        merchantLookup.require(merchantId);
        ApiClient client = apiClientRepository.findByIdAndOrganisationIdAndDeletedFalse(clientId, merchantId)
                .orElseThrow(() -> new NotFoundException(CLIENT_NOT_FOUND));
        if (StatusCodes.REVOKED.equals(client.getStatus())) {
            throw ValidationException.field("status", "A revoked API client cannot be changed.");
        }
        return client;
    }

    private void markUpdatedAndSave(final ApiClient client) {
        client.setUpdatedAt(DbTime.now(clock));
        apiClientRepository.save(client);
    }

    private void validateEnvironment(final long merchantId, final String environment) {
        if (!MerchantAccessCodes.ENVIRONMENTS.contains(environment)) {
            throw ValidationException.field("environment", "Use " + MerchantAccessCodes.SANDBOX + " or " + MerchantAccessCodes.LIVE + ".");
        }
        if (MerchantAccessCodes.LIVE.equals(environment)) {
            requireActiveFeature(merchantId);
        }
    }

    /** A live client is only useful once the merchant has at least one feature (Collection, Payout) active. */
    private void requireActiveFeature(final long merchantId) {
        boolean hasActiveFeature = organisationProductRepository.findByOrganisationIdInAndDeletedFalse(List.of(merchantId)).stream()
                .anyMatch(product -> MerchantFeature.fromProductCode(product.getProduct().getCode()).isPresent()
                        && StatusCodes.ACTIVE.equals(product.getStatus()));
        if (!hasActiveFeature) {
            throw new ValidationException(ErrorCode.LIVE_NOT_ALLOWED, "Enable a merchant feature before creating a live API client.", null);
        }
    }

    private static String validName(final String name) {
        String trimmed = name.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_NAME_LENGTH) {
            throw ValidationException.field("name", "Enter a name up to " + MAX_NAME_LENGTH + " characters.");
        }
        return trimmed;
    }

    private static void validateTokenTtl(final int seconds) {
        if (seconds < MIN_TOKEN_TTL_SECONDS || seconds > MAX_TOKEN_TTL_SECONDS) {
            throw ValidationException.field("accessTokenTtlSeconds",
                    "Use " + MIN_TOKEN_TTL_SECONDS + " to " + MAX_TOKEN_TTL_SECONDS + " seconds.");
        }
    }

    /** The requested roles: distinct, each an API client role, each provisioned in {@code role}. */
    private List<Role> resolveRoles(final List<String> codes) {
        boolean distinct = codes != null && new HashSet<>(codes).size() == codes.size();
        if (codes == null || codes.isEmpty() || !distinct || !MerchantAccessCodes.API_CLIENT_ROLES.containsAll(codes)) {
            throw new ValidationException(ErrorCode.MERCHANT_ROLE_ONLY,
                    "Choose " + MerchantAccessCodes.MERCHANT_VIEWER + " or " + MerchantAccessCodes.MERCHANT_MAKER + ".", null);
        }
        List<Role> roles = roleRepository.findByCodeInAndDeletedFalse(codes);
        if (roles.size() != codes.size()) {
            throw ValidationException.field("roles", "A merchant role is not provisioned.");
        }
        return roles;
    }

    /** Soft-deletes the client's current role assignments and adds one per new role. */
    private void replaceRoles(final ApiClient client, final List<Role> roles) {
        List<RoleAssignment> current = roleAssignmentRepository.findByApiClientIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(client.getId(), client.getOrganisationId());
        current.forEach(assignment -> assignment.setDeleted(true));
        roleAssignmentRepository.saveAll(current);
        roles.forEach(role -> roleAssignmentRepository.save(apiClientMapper.toNewRoleAssignment(client, role)));
    }

    private List<RoleOptionResponse> roleOptions() {
        return roleRepository.findByCodeInAndDeletedFalse(List.copyOf(MerchantAccessCodes.API_CLIENT_ROLES)).stream()
                .map(RoleOptionResponse::of)
                .toList();
    }

    private ApiClientResponse toResponse(final ApiClient client) {
        List<String> roleCodes = roleAssignmentRepository.findByApiClientIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(client.getId(), client.getOrganisationId())
                .stream().map(assignment -> assignment.getRole().getCode()).toList();
        return apiClientMapper.toClientResponse(client, roleCodes);
    }

    /** Responses for a page of the merchant's clients, with every client's roles loaded in one query. */
    private List<ApiClientResponse> toResponses(final long merchantId, final List<ApiClient> clients) {
        if (clients.isEmpty()) {
            return List.of();
        }
        Map<Long, List<String>> roleCodes = roleAssignmentRepository
                .findByApiClientIdInAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(
                        clients.stream().map(ApiClient::getId).toList(), merchantId).stream()
                .collect(Collectors.groupingBy(RoleAssignment::getApiClientId,
                        Collectors.mapping(assignment -> assignment.getRole().getCode(), Collectors.toList())));
        return clients.stream()
                .map(client -> apiClientMapper.toClientResponse(client, roleCodes.getOrDefault(client.getId(), List.of())))
                .toList();
    }

    private static AuditAction auditActionFor(final StatusAction action) {
        return switch (action) {
            case SUSPEND -> AuditAction.API_CLIENT_SUSPENDED;
            case REACTIVATE -> AuditAction.API_CLIENT_REACTIVATED;
            case REVOKE -> AuditAction.API_CLIENT_REVOKED;
        };
    }

    /** @param oldStatus the status before a status change, otherwise {@code null}; the new status is the client's */
    private void recordAudit(final AuditAction action, final ApiClient client, final String oldStatus, final AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(action)
                .aboutMerchant(client.getOrganisationId())
                .oldValues(oldStatus == null ? null : Map.of(AuditFields.CLIENT_ID, client.getId(), AuditFields.STATUS, oldStatus))
                .newValues(Map.of(AuditFields.CLIENT_ID, client.getId(), AuditFields.STATUS, client.getStatus()))
                .build());
    }
}
