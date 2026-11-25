package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.config.AuthProperties;
import com.egroup.creawmerl.platform.auth.dto.TokenPairResponseDto;
import com.egroup.creawmerl.platform.auth.model.ApiClient;
import com.egroup.creawmerl.platform.auth.repository.ApiClientRepository;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.RateLimitedException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Sign-in for third-party systems (the channels service first) with a client key and secret: no code step,
 * and the same token pair a staff sign-in gets, refreshed and ended through the usual routes. The session
 * names the client, so routes for clients only can tell it from a person's.
 *
 * <p><b>Not revealing clients.</b> An unknown key, a wrong secret, an inactive client and a disabled service
 * account all get the same 403; an unknown key is checked against a dummy BCrypt hash so it takes as long.
 * There is no lockout, so knowing a key can't lock the client out; bursts get 429 per key per minute.</p>
 */
@Slf4j
@Service
public class ClientSignInService {

    static final String WRONG_CLIENT = "The client key or secret is wrong.";
    static final String TOO_MANY = "Too many sign-in attempts. Please wait and try again.";
    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    private final ApiClientRepository apiClientRepository;
    private final UserAccountService userAccountService;
    private final PasswordEncoder passwordEncoder;
    private final RedisUtil redis;
    private final SessionService sessionService;
    private final AuthProperties properties;
    private final String dummySecretHash;

    public ClientSignInService(final ApiClientRepository apiClientRepository, final UserAccountService userAccountService,
                               final PasswordEncoder passwordEncoder, final RedisUtil redis, final SessionService sessionService,
                               final AuthProperties properties) {
        this.apiClientRepository = apiClientRepository;
        this.userAccountService = userAccountService;
        this.passwordEncoder = passwordEncoder;
        this.redis = redis;
        this.sessionService = sessionService;
        this.properties = properties;
        this.dummySecretHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Checks the key and secret and opens a client session.
     *
     * @throws RateLimitedException 429 past the per-key limit for this minute, before the secret is checked
     * @throws ForbiddenException   403 for an unknown key, a wrong secret, or an inactive client or service account
     */
    @Transactional(readOnly = true)
    public TokenPairResponseDto signIn(final String clientKey, final String clientSecret) {
        requireUnderRateLimit(clientKey);
        Optional<ApiClient> client = apiClientRepository.findByClientKeyAndDeletedFalse(clientKey);
        boolean secretMatches = passwordEncoder.matches(clientSecret, client.map(ApiClient::getSecretHash).orElse(dummySecretHash));
        boolean canSignIn = client.filter(ApiClient::isActive)
                .flatMap(active -> userAccountService.findById(active.getUserId()))
                .map(UserAccount::canSignIn).orElse(false);

        if (!secretMatches || !canSignIn) {
            log.warn("[AUTH][ClientToken] client sign-in refused: clientId={}", client.map(ApiClient::getId).orElse(null));
            throw new ForbiddenException(WRONG_CLIENT);
        }
        log.info("[AUTH][ClientToken] client signed in: clientId={}", client.get().getId());
        return sessionService.openSession(client.get().getUserId(), client.get().getId());
    }

    private void requireUnderRateLimit(final String clientKey) {
        String key = RedisKeys.clientTokenRate(Hashing.hashSha256(clientKey));
        if (redis.increment(key, RATE_WINDOW) > properties.clientTokenMaxPerMinute()) {
            log.warn("[AUTH][ClientToken] client sign-in rate limited");
            throw new RateLimitedException(TOO_MANY, Math.max(1, redis.ttl(key).toSeconds()));
        }
    }
}
