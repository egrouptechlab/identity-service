package com.stride.onboarding.auth.service;

import com.stride.onboarding.auth.dto.ApiClientDtos;
import com.stride.onboarding.auth.mapper.ApiClientMapper;
import com.stride.onboarding.auth.model.ApiClient;
import com.stride.onboarding.auth.model.AuthCodes;
import com.stride.onboarding.auth.model.Role;
import com.stride.onboarding.auth.model.RoleAssignment;
import com.stride.onboarding.auth.model.StatusAction;
import com.stride.onboarding.auth.repository.ApiClientRepository;
import com.stride.onboarding.auth.repository.RoleAssignmentRepository;
import com.stride.onboarding.auth.repository.RoleRepository;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.repository.OrganisationProductRepository;
import com.stride.onboarding.merchant.service.MerchantLookup;
import com.stride.onboarding.shared.audit.AuditAction;
import com.stride.onboarding.shared.audit.AuditFields;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.audit.Auditable;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.dto.AuditEntry;
import com.stride.onboarding.shared.exception.ErrorCode;
import com.stride.onboarding.shared.exception.NotFoundException;
import com.stride.onboarding.shared.exception.ValidationException;
import com.stride.onboarding.shared.model.StatusCodes;
import com.stride.onboarding.shared.util.DbTime;
import com.stride.onboarding.shared.util.RandomTokens;
import com.stride.onboarding.shared.validation.CidrValidator;
import com.stride.onboarding.shared.validation.ReasonValidator;
import java.time.Clock;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

    private final ApiClientRepository apiClientRepository;
    private final RoleRepository roleRepository;
    private final RoleAssignmentRepository roleAssignmentRepository;
    private final MerchantLookup merchantLookup;
    private final OrganisationProductRepository organisationProductRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApiClientMapper apiClientMapper;
    private final AuditWriter auditWriter;
    private final Clock clock;

    @Transactional(readOnly = true)
    public ApiClientDtos.Listing list(final long merchantId) {
        merchantLookup.require(merchantId);
        List<ApiClientDtos.Client> clients = apiClientRepository.findByOrganisationIdAndDeletedFalseOrderByCreatedAtDesc(merchantId)
                .stream().map(this::toDto).toList();
        return new ApiClientDtos.Listing(clients, roleOptions());
    }

    @Auditable
    @Transactional
    public ApiClientDtos.SecretResult create(final long merchantId, final ApiClientDtos.Create request, final AccessSession actor) {
        merchantLookup.require(merchantId);
        validateEnvironment(merchantId, request.environment());
        int tokenTtl = request.accessTokenTtlSeconds() == null ? DEFAULT_TOKEN_TTL_SECONDS : request.accessTokenTtlSeconds();
        validateTokenTtl(tokenTtl);
        validateAllowedIps(request.allowedIps());
        List<Role> roles = resolveRoles(request.roles());

        String secret = RandomTokens.urlSafe(SECRET_BYTES);
        ApiClient client = apiClientRepository.saveAndFlush(apiClientMapper.toNewApiClient(merchantId, request,
                validName(request.name()), newClientId(request.environment(), merchantId), passwordEncoder.encode(secret),
                tokenTtl, DbTime.now(clock)));
        replaceRoles(client, roles);
        recordAudit(AuditAction.API_CLIENT_CREATED, merchantId, client.getId(), null, StatusCodes.ACTIVE, actor);
        return new ApiClientDtos.SecretResult(toDto(client), secret);
    }

    @Auditable
    @Transactional
    public ApiClientDtos.Client update(final long merchantId, final long clientId, final ApiClientDtos.Update request,
                                      final AccessSession actor) {
        ApiClient client = requireEditableClient(merchantId, clientId);
        if (request.name() != null) {
            client.setName(validName(request.name()));
        }
        if (request.allowedIps() != null) {
            validateAllowedIps(request.allowedIps());
            client.setAllowedIps(List.copyOf(request.allowedIps()));
        }
        if (request.accessTokenTtlSeconds() != null) {
            validateTokenTtl(request.accessTokenTtlSeconds());
            client.setAccessTokenTtlSeconds(request.accessTokenTtlSeconds());
        }
        if (request.roles() != null) {
            replaceRoles(client, resolveRoles(request.roles()));
        }
        markUpdatedAndSave(client);
        recordAudit(AuditAction.API_CLIENT_CHANGED, merchantId, clientId, null, client.getStatus(), actor);
        return toDto(client);
    }

    /** Issues a new secret. The old one keeps working for {@link #PREVIOUS_SECRET_GRACE}. */
    @Auditable
    @Transactional
    public ApiClientDtos.SecretResult rotate(final long merchantId, final long clientId, final AccessSession actor) {
        ApiClient client = requireEditableClient(merchantId, clientId);
        String secret = RandomTokens.urlSafe(SECRET_BYTES);
        client.setPreviousSecretHash(client.getClientSecretHash());
        client.setPreviousSecretExpiresAt(DbTime.now(clock).plus(PREVIOUS_SECRET_GRACE));
        client.setClientSecretHash(passwordEncoder.encode(secret));
        markUpdatedAndSave(client);
        recordAudit(AuditAction.API_CLIENT_SECRET_ROTATED, merchantId, clientId, null, client.getStatus(), actor);
        return new ApiClientDtos.SecretResult(toDto(client), secret);
    }

    @Auditable
    @Transactional
    public ApiClientDtos.Client changeStatus(final long merchantId, final long clientId, final ApiClientDtos.Status request,
                                            final AccessSession actor) {
        ApiClient client = requireEditableClient(merchantId, clientId);
        StatusAction action = StatusAction.parse(request.action(), StatusAction.SUSPEND, StatusAction.REACTIVATE, StatusAction.REVOKE);
        String reason = action.needsReason() ? ReasonValidator.requireReason("reason", request.reason()) : null;
        if (action == StatusAction.REACTIVATE && AuthCodes.LIVE.equals(client.getEnvironment())) {
            requireActiveFeature(merchantId);
        }

        String oldStatus = client.getStatus();
        client.setStatus(action.resultingStatus());
        client.setStatusDescription(reason);
        markUpdatedAndSave(client);
        recordAudit(auditActionFor(action), merchantId, clientId, oldStatus, client.getStatus(), actor);
        return toDto(client);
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
        if (!AuthCodes.ENVIRONMENTS.contains(environment)) {
            throw ValidationException.field("environment", "Use " + AuthCodes.SANDBOX + " or " + AuthCodes.LIVE + ".");
        }
        if (AuthCodes.LIVE.equals(environment)) {
            requireActiveFeature(merchantId);
        }
    }

    /** A live client is only useful once the merchant has at least one feature (Collection, Payout) active. */
    private void requireActiveFeature(final long merchantId) {
        boolean hasActiveFeature = organisationProductRepository.findActiveByOrganisationIdIn(List.of(merchantId)).stream()
                .anyMatch(product -> !MerchantCodes.PSP_PRODUCT.equals(product.getProduct().getCode())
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
            throw ValidationException.field("access_token_ttl_seconds",
                    "Use " + MIN_TOKEN_TTL_SECONDS + " to " + MAX_TOKEN_TTL_SECONDS + " seconds.");
        }
    }

    private static void validateAllowedIps(final List<String> cidrs) {
        if (cidrs != null && !cidrs.stream().allMatch(CidrValidator::isValid)) {
            throw ValidationException.field("allowed_ips", "Use numeric IPv4 or IPv6 CIDR ranges.");
        }
    }

    /** The requested roles: distinct, each an API client role, each provisioned in {@code role}. */
    private List<Role> resolveRoles(final List<String> codes) {
        boolean distinct = codes != null && new HashSet<>(codes).size() == codes.size();
        if (codes == null || codes.isEmpty() || !distinct || !AuthCodes.API_CLIENT_ROLES.containsAll(codes)) {
            throw new ValidationException(ErrorCode.MERCHANT_ROLE_ONLY,
                    "Choose " + AuthCodes.MERCHANT_VIEWER + " or " + AuthCodes.MERCHANT_MAKER + ".", null);
        }
        List<Role> roles = roleRepository.findByCodeInAndDeletedFalse(codes);
        if (roles.size() != codes.size()) {
            throw ValidationException.field("roles", "A merchant role is not provisioned.");
        }
        return roles;
    }

    /** Soft-deletes the client's current role assignments and adds one per new role. */
    private void replaceRoles(final ApiClient client, final List<Role> roles) {
        List<RoleAssignment> current = roleAssignmentRepository.findByApiClientIdAndOrganisationId(client.getId(), client.getOrganisationId());
        current.forEach(assignment -> assignment.setDeleted(true));
        roleAssignmentRepository.saveAll(current);
        roles.forEach(role -> roleAssignmentRepository.save(apiClientMapper.toNewRoleAssignment(client, role)));
    }

    private List<ApiClientDtos.RoleOption> roleOptions() {
        return roleRepository.findByCodeInAndDeletedFalse(List.copyOf(AuthCodes.API_CLIENT_ROLES)).stream()
                .map(apiClientMapper::toRoleOptionDto)
                .toList();
    }

    private ApiClientDtos.Client toDto(final ApiClient client) {
        List<String> roleCodes = roleAssignmentRepository.findByApiClientIdAndOrganisationId(client.getId(), client.getOrganisationId())
                .stream().map(assignment -> assignment.getRole().getCode()).toList();
        return apiClientMapper.toClientDto(client, roleCodes);
    }

    private static AuditAction auditActionFor(final StatusAction action) {
        return switch (action) {
            case SUSPEND -> AuditAction.API_CLIENT_SUSPENDED;
            case REACTIVATE -> AuditAction.API_CLIENT_REACTIVATED;
            case REVOKE -> AuditAction.API_CLIENT_REVOKED;
        };
    }

    private void recordAudit(final AuditAction action, final long merchantId, final long clientId, final String oldStatus,
                             final String newStatus, final AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(action)
                .aboutMerchant(merchantId)
                .oldValues(oldStatus == null ? null : Map.of(AuditFields.CLIENT_ID, clientId, AuditFields.STATUS, oldStatus))
                .newValues(Map.of(AuditFields.CLIENT_ID, clientId, AuditFields.STATUS, newStatus))
                .build());
    }
}
