package com.stride.identity.auth.service;

import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.auth.dto.LoginChallengeResponse;
import com.stride.identity.auth.dto.TokenPairResponse;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.GoneException;
import com.stride.identity.shared.exception.RateLimitedException;
import com.stride.identity.shared.redis.RedisKeys;
import com.stride.identity.shared.redis.RedisUtil;
import com.stride.identity.shared.util.Hashing;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.util.TextValues;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * The second sign-in step for back-office accounts: a correct password opens a challenge and
 * sends a 6-digit code; only the right code opens a session. Redis-only: the code's hash, the
 * wrong-code counter, the resend counter and the resend cooldown all expire with the challenge.
 *
 * <p>The code is stored as a SHA-256 hash salted with its challenge id, so it only works where it
 * was issued. The wrong-code limit and the short expiry stop guessing, not a slow hash.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SignInChallengeService {

    static final String WRONG_CODE = "Incorrect code. %d attempt%s left.";
    static final String CHALLENGE_GONE = "This code has expired. Please sign in again.";
    static final String RESEND_TOO_SOON = "Please wait before requesting another code.";
    private static final int CODE_LENGTH = 6;
    private static final String SEPARATOR = ":";

    private final UserAccountRepository userAccountRepository;
    private final RedisUtil redis;
    private final AuthProperties properties;
    private final SignInCodeNotifier notifier;
    private final SessionService sessionService;

    /** An open challenge as stored in Redis: who it is for and the hash of the code that was sent. */
    @Value
    static class OpenChallenge {
        long userId;
        String codeHash;

        String toStoredValue() {
            return userId + SEPARATOR + codeHash;
        }

        static OpenChallenge fromStoredValue(final String value) {
            String[] parts = value.split(SEPARATOR, 2);
            if (parts.length != 2) {
                throw new GoneException(CHALLENGE_GONE);
            }
            return new OpenChallenge(Long.parseLong(parts[0]), parts[1]);
        }
    }

    /** Opens a challenge for an account whose password was just checked, and sends the code. */
    public LoginChallengeResponse open(final UserAccount account) {
        String challengeId = UUID.randomUUID().toString();
        String code = newCode();
        store(challengeId, account.getId(), code);
        Person person;
        try {
            person = notifier.sendCode(account, code);
        } catch (RuntimeException failure) {
            redis.delete(RedisKeys.challenge(challengeId));
            throw failure;
        }
        log.info("[AUTH][Login] challenge opened: userId={}", account.getId());
        return LoginChallengeResponse.builder()
                .challengeId(challengeId)
                .maskedPhone(TextValues.maskPhone(person.getPhoneNumber()))
                .maskedEmail(TextValues.maskEmail(person.getEmail()))
                .build();
    }

    /**
     * Redeems the code: the right one ends the challenge and opens a session.
     *
     * @throws ForbiddenException 403 for a wrong code before the limit
     * @throws GoneException      410 when the challenge expired, was used, or got too many wrong codes
     */
    public TokenPairResponse verify(final String challengeId, final String code) {
        OpenChallenge challenge = find(challengeId);
        if (!hashesMatch(codeHash(challengeId, code), challenge.getCodeHash())) {
            long wrong = redis.increment(RedisKeys.challengeWrongCount(challengeId), properties.getChallengeTtl());
            if (wrong >= properties.getMaxWrongCodes()) {
                redis.delete(RedisKeys.allChallengeKeys(challengeId));
                log.warn("[AUTH][Verify] too many wrong codes, challenge closed: userId={}", challenge.getUserId());
                throw new GoneException(CHALLENGE_GONE);
            }
            throw new ForbiddenException(attemptsLeft(properties.getMaxWrongCodes() - wrong));
        }
        // Single use: of two requests with the right code, only one consumes the challenge.
        if (redis.getAndDelete(RedisKeys.challenge(challengeId)) == null) {
            throw new GoneException(CHALLENGE_GONE);
        }
        redis.delete(RedisKeys.allChallengeKeys(challengeId));
        UserAccount account = accountThatCanSignIn(challenge.getUserId());
        log.info("[AUTH][Login] signed in: userId={}", account.getId());
        return sessionService.openSession(account);
    }

    /**
     * Sends a new code for an open challenge, replacing the old one and restarting its validity and
     * wrong-code count.
     *
     * @throws GoneException        410 when the challenge is no longer open
     * @throws RateLimitedException 429 within the cooldown or past the resend limit
     */
    public void resend(final String challengeId) {
        OpenChallenge challenge = find(challengeId);
        String cooldownKey = RedisKeys.challengeResendCooldown(challengeId);
        if (!redis.setIfAbsent(cooldownKey, RedisUtil.MARKER, properties.getResendCooldown())) {
            throw new RateLimitedException(RESEND_TOO_SOON, properties.getResendCooldown());
        }
        long resends = redis.increment(RedisKeys.challengeResends(challengeId), properties.getChallengeTtl());
        if (resends > properties.getMaxResends()) {
            throw new RateLimitedException(RESEND_TOO_SOON, properties.getResendCooldown());
        }
        UserAccount account = accountThatCanSignIn(challenge.getUserId());
        String code = newCode();
        store(challengeId, account.getId(), code);
        redis.delete(RedisKeys.challengeWrongCount(challengeId));
        try {
            notifier.sendCode(account, code);
        } catch (RuntimeException failure) {
            // Let the user try again at once rather than wait out the cooldown for a code never sent.
            redis.delete(cooldownKey);
            throw failure;
        }
    }

    static String attemptsLeft(final long left) {
        return WRONG_CODE.formatted(left, left == 1 ? "" : "s");
    }

    /** A random 6-digit code, or the fixed test code when one is configured (local and dev only). */
    private String newCode() {
        return properties.hasFixedCode() ? properties.getFixedCode() : RandomTokens.digits(CODE_LENGTH);
    }

    private static String codeHash(final String challengeId, final String code) {
        return Hashing.hashSha256(challengeId + SEPARATOR + code);
    }

    private static boolean hashesMatch(final String first, final String second) {
        return MessageDigest.isEqual(first.getBytes(StandardCharsets.UTF_8), second.getBytes(StandardCharsets.UTF_8));
    }

    private UserAccount accountThatCanSignIn(final long userId) {
        return userAccountRepository.findById(userId).filter(UserAccount::canSignIn)
                .orElseThrow(() -> new GoneException(CHALLENGE_GONE));
    }

    private void store(final String challengeId, final long userId, final String code) {
        redis.set(RedisKeys.challenge(challengeId), new OpenChallenge(userId, codeHash(challengeId, code)).toStoredValue(),
                properties.getChallengeTtl());
    }

    private OpenChallenge find(final String challengeId) {
        String stored = redis.get(RedisKeys.challenge(challengeId));
        if (stored == null) {
            throw new GoneException(CHALLENGE_GONE);
        }
        return OpenChallenge.fromStoredValue(stored);
    }
}
