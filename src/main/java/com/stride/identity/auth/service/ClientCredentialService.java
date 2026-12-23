package com.stride.identity.auth.service;

import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.platform.reference.OrganisationProductStatus;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.stride.identity.platform.reference.ApiClientStatus;
import com.stride.identity.auth.dto.ClientAccessTokenResponse;
import com.stride.identity.auth.dto.ClientCredentialsRequest;
import com.stride.identity.auth.model.SessionGrants;
import com.stride.identity.auth.model.RoleGrant;
import com.stride.identity.auth.model.UserGrants;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.platform.account.ApiClientRepository;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.shared.exception.LockedException;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.util.UserMessages;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Exchanges merchant machine credentials and resolves their current peer grants.
 */
@Service
@RequiredArgsConstructor
public class ClientCredentialService {
    private static final String SANDBOX = "SANDBOX";
    private static final String LIVE = "LIVE";
    private static final Set<String> KYB_CODES = Set.of("psp");
    private static final Set<String> FEATURE_CODES = Set.of("PSP_COLLECTION", "PSP_PAYOUT");
    private static final Set<String> CLIENT_ROLES = Set.of("MERCHANT_VIEWER", "MERCHANT_MAKER");

    private final ApiClientRepository apiClientRepository;
    private final OrganisationRepository organisationRepository;
    private final OrganisationProductRepository organisationProductRepository;
    private final RoleAssignmentRepository roleAssignmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final SignInLockout lockout;
    private final SessionService sessions;
    private final Clock clock;
    private final AuthProperties properties;

    /**
     * Issues a short-lived access token to a client that presents its key and secret.
     *
     * @throws LockedException       423 while sign-in is locked for this client key, or when this
     *                               failure crosses the lockout threshold
     * @throws UnauthorizedException 401 for an unknown key, a wrong secret, or a client that can't
     *                               be used now, below the lockout threshold
     */
    @Transactional
    public ClientAccessTokenResponse issueAccessToken(ClientCredentialsRequest request) {
        Optional<ApiClient> registeredClient = apiClientRepository.findByClientKeyAndDeletedFalse(request.getClientKey());
        String subject = lockout.subjectForIdentifier("client:" + request.getClientKey());
        lockout.requireNotLocked(subject);

        String secret = request.getClientSecret();
        // Always compared, even for an unknown client, so the response time doesn't reveal which client keys exist.
        String currentHash = registeredClient.map(ApiClient::getClientSecretHash).orElse(TimingSafeHash.NO_MATCH);
        boolean matchesCurrent = passwordEncoder.matches(secret, currentHash);
        boolean matchesPrevious = registeredClient.map(candidate -> matchesPreviousSecret(candidate, secret)).orElse(false);

        ApiClient client = registeredClient
                .filter(candidate -> matchesCurrent || matchesPrevious)
                .filter(candidate -> isActive(candidate) && hasActiveRole(candidate))
                .orElseThrow(() -> lockout.recordFailure(subject));

        lockout.clearFailures(subject);
        ClientAccessTokenResponse token = sessions.openClientSession(client.getId(), Duration.ofSeconds(client.getAccessTokenTtlSeconds()));
        apiClientRepository.markUsed(client.getId(), clock.instant());
        return token;
    }

    @Transactional(readOnly = true)
    public SessionGrants resolveGrants(long clientId) {
        ApiClient client = apiClientRepository.findById(clientId)
                .filter(this::isActive)
                .orElseThrow(() -> new UnauthorizedException(UserMessages.SESSION_ENDED));
        List<RoleGrant> grants = activeRoles(client).stream()
                .map(role -> new RoleGrant(role, client.getOrganisationId()))
                .toList();
        if (grants.isEmpty()) {
            throw new UnauthorizedException(UserMessages.SESSION_ENDED);
        }
        return new SessionGrants(grants.stream()
                .map(RoleGrant::getRole)
                .collect(Collectors.toUnmodifiableSet()), new UserGrants(client.getOrganisationId(), grants));
    }

    /**
     * The secret replaced by the last rotation, which keeps working until its grace period ends.
     */
    private boolean matchesPreviousSecret(ApiClient client, String secret) {
        return client.hasUsablePreviousSecret(clock.instant()) && passwordEncoder.matches(secret, client.getPreviousSecretHash());
    }

    /**
     * Whether the client may be used on this deployment now: a sandbox client needs only its merchant, a live one an approved merchant.
     */
    private boolean isActive(ApiClient client) {
        return isEnabledHere(client) && organisationRepository.findByIdAndDeletedFalse(client.getOrganisationId())
                .filter(merchant -> SANDBOX.equals(client.getEnvironment()) || mayUseLive(client, merchant))
                .isPresent();
    }

    private boolean isEnabledHere(ApiClient client) {
        return !client.isDeleted() && client.getStatus() == ApiClientStatus.ACTIVE && client.getOrganisationId() != null
                && properties.getClientEnvironment().equals(client.getEnvironment());
    }

    /**
     * A live client needs an active merchant with approved KYB and at least one active feature.
     */
    private boolean mayUseLive(ApiClient client, Organisation merchant) {
        if (!LIVE.equals(client.getEnvironment()) || merchant.getStatus() != OrganisationStatus.ACTIVE) {
            return false;
        }
        List<OrganisationProduct> merchantProducts = organisationProductRepository.findByOrganisationIdInAndDeletedFalse(List.of(client.getOrganisationId()));
        return hasActiveProduct(merchantProducts, KYB_CODES) && hasActiveProduct(merchantProducts, FEATURE_CODES);
    }

    private static boolean hasActiveProduct(List<OrganisationProduct> merchantProducts, Set<String> productCodes) {
        return merchantProducts.stream()
                .anyMatch(product -> productCodes.contains(product.getProduct().getCode()) && product.getStatus() == OrganisationProductStatus.ACTIVE);
    }

    private boolean hasActiveRole(ApiClient client) {
        return !activeRoles(client).isEmpty();
    }

    private List<String> activeRoles(ApiClient client) {
        return roleAssignmentRepository.findActiveByApiClientIdAndOrganisationId(client.getId(), client.getOrganisationId()).stream()
                .map(assignment -> assignment.getRole().getCode())
                .filter(CLIENT_ROLES::contains)
                .distinct()
                .toList();
    }
}
