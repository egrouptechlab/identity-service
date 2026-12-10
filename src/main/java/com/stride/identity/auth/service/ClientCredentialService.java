package com.stride.identity.auth.service;

import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.auth.dto.ClientAccessTokenResponse;
import com.stride.identity.auth.dto.ClientCredentialsRequest;
import com.stride.identity.auth.dto.IntrospectionSnapshot;
import com.stride.identity.auth.dto.RoleGrant;
import com.stride.identity.auth.dto.UserGrants;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.platform.account.ApiClientRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.util.UserMessages;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Exchanges merchant machine credentials and resolves their current peer grants. */
@Service
@RequiredArgsConstructor
public class ClientCredentialService {
    private static final String DUMMY_SECRET_HASH = "$2a$10$PdvS5nUvShXa3sMNgFnBJOASHJOS49JQWbl0h2bJhQ52CUenj.kCG";
    private static final Set<String> FEATURE_CODES = Set.of("PSP_COLLECTION", "PSP_PAYOUT");
    private static final Set<String> CLIENT_ROLES = Set.of("MERCHANT_VIEWER", "MERCHANT_MAKER");

    private final ApiClientRepository clients;
    private final OrganisationRepository organisations;
    private final OrganisationProductRepository products;
    private final RoleAssignmentRepository assignments;
    private final PasswordEncoder passwordEncoder;
    private final SignInLockout lockout;
    private final SessionService sessions;
    private final Clock clock;
    private final AuthProperties properties;

    @Transactional
    public ClientAccessTokenResponse exchange(final ClientCredentialsRequest request) {
        ApiClient client = clients.findByClientIdAndDeletedFalse(request.clientId()).orElse(null);
        String subject = lockout.subjectFor(null, "client:" + request.clientId());
        lockout.requireNotLocked(subject);

        String currentHash = client == null ? DUMMY_SECRET_HASH : client.getClientSecretHash();
        boolean currentMatches = passwordEncoder.matches(request.clientSecret(),
                currentHash == null ? DUMMY_SECRET_HASH : currentHash);
        boolean previousMatches = client != null && client.getPreviousSecretHash() != null
                && client.getPreviousSecretExpiresAt() != null
                && client.getPreviousSecretExpiresAt().isAfter(clock.instant())
                && passwordEncoder.matches(request.clientSecret(), client.getPreviousSecretHash());
        if (client == null || (!currentMatches && !previousMatches) || !isActive(client)) {
            throw lockout.recordFailure(subject);
        }
        if (activeRoles(client).isEmpty()) {
            throw lockout.recordFailure(subject);
        }

        lockout.clearFailures(subject);
        ClientAccessTokenResponse token = sessions.openClientSession(client.getId(),
                Duration.ofSeconds(client.getAccessTokenTtlSeconds()));
        client.setLastUsedAt(clock.instant());
        clients.save(client);
        return token;
    }

    @Transactional(readOnly = true)
    public IntrospectionSnapshot snapshotFor(final long clientId) {
        ApiClient client = clients.findById(clientId).filter(this::isActive)
                .orElseThrow(() -> new UnauthorizedException(UserMessages.SESSION_ENDED));
        List<RoleGrant> grants = activeRoles(client).stream()
                .map(role -> new RoleGrant(role, client.getOrganisationId()))
                .toList();
        if (grants.isEmpty()) {
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        return new IntrospectionSnapshot(grants.stream().map(RoleGrant::role).collect(java.util.stream.Collectors.toUnmodifiableSet()),
                new UserGrants(client.getOrganisationId(), grants));
    }

    private boolean isActive(final ApiClient client) {
        if (client.isDeleted() || !StatusCodes.ACTIVE.equals(client.getStatus()) || client.getOrganisationId() == null
                || !properties.getClientEnvironment().equals(client.getEnvironment())) {
            return false;
        }
        var merchant = organisations.findByIdAndDeletedFalse(client.getOrganisationId());
        if (merchant.isEmpty()) {
            return false;
        }
        if ("SANDBOX".equals(client.getEnvironment())) {
            return true;
        }
        if (!"LIVE".equals(client.getEnvironment()) || !StatusCodes.ACTIVE.equals(merchant.get().getStatus())) {
            return false;
        }
        var merchantProducts = products.findByOrganisationIdInAndDeletedFalse(List.of(client.getOrganisationId()));
        boolean kybApproved = merchantProducts.stream().anyMatch(product -> "psp".equals(product.getProduct().getCode())
                && StatusCodes.ACTIVE.equals(product.getStatus()));
        boolean featureActive = merchantProducts.stream().anyMatch(product -> FEATURE_CODES.contains(product.getProduct().getCode())
                && StatusCodes.ACTIVE.equals(product.getStatus()));
        return kybApproved && featureActive;
    }

    private List<String> activeRoles(final ApiClient client) {
        return assignments.findByApiClientIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(client.getId(), client.getOrganisationId()).stream()
                .map(assignment -> assignment.getRole().getCode())
                .filter(CLIENT_ROLES::contains)
                .distinct()
                .toList();
    }
}
