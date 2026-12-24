package com.stride.identity.auth.service;

import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.auth.dto.LoginChallengeResponse;
import com.stride.identity.auth.dto.TokenPairResponse;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.shared.exception.GoneException;
import com.stride.identity.shared.exception.RateLimitedException;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.redis.RedisKeys;
import com.stride.identity.shared.redis.RedisUtil;
import com.stride.identity.shared.util.Sha256Hasher;
import com.stride.identity.shared.util.ContactMasker;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * The second sign-in step for back-office accounts: a correct password opens a challenge and
 * sends a 6-digit code (for now always {@value #STATIC_CODE}); only the right code opens a session. Redis-only: the code's hash, the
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
    /** Every sign-in code, until the SMS provider is live; then generate them with {@code RandomTokens.digits(6)}. */
    private static final String STATIC_CODE = "123456";
    private static final String SEPARATOR = ":";

    private final UserAccountRepository userAccountRepository;
    private final RedisUtil redis;
    private final AuthProperties properties;
    private final SignInCodeNotifier notifier;
    private final SessionService sessionService;

    /** Opens a challenge for an account whose password was just checked, and sends the code. */
    public LoginChallengeResponse openChallenge(UserAccount account) {
        String challengeId = UUID.randomUUID().toString();
        String code = newCode();
        store(challengeId, account.getId(), code);
        Person person = notifier.sendCode(account, code);
        log.info("[AUTH][Login] challenge opened: userId={}", account.getId());
        return LoginChallengeResponse.builder()
                .challengeId(challengeId)
                .maskedPhone(ContactMasker.maskPhone(person.getPhoneNumber()))
                .maskedEmail(ContactMasker.maskEmail(person.getEmail()))
                .build();
    }

    /**
     * Redeems the code: the right one ends the challenge and opens a session.
     *
     * @throws UnauthorizedException 401 for a wrong code before the limit
     * @throws GoneException         410 when the challenge expired, was used, or got too many wrong codes
     */
    public TokenPairResponse verifyChallenge(String challengeId, String code) {
        long userId = userIdFor(challengeId);
        String storedCodeHash = redis.get(RedisKeys.challengeCode(challengeId));
        if (storedCodeHash == null) {
            throw challengeGone();
        }
        if (!hashesMatch(codeHash(challengeId, code), storedCodeHash)) {
            long wrong = redis.increment(RedisKeys.challengeWrongCount(challengeId), properties.getChallengeTtl());
            if (wrong >= properties.getMaxWrongCodes()) {
                redis.delete(RedisKeys.allChallengeKeys(challengeId));
                log.warn("[AUTH][Verify] too many wrong codes, challenge closed: userId={}", userId);
                throw challengeGone();
            }
            throw new UnauthorizedException(attemptsLeft(properties.getMaxWrongCodes() - wrong));
        }
        // Single use: of two requests with the right code, only one consumes the challenge.
        if (redis.getAndDelete(RedisKeys.challenge(challengeId)) == null) {
            throw challengeGone();
        }
        redis.delete(RedisKeys.allChallengeKeys(challengeId));
        UserAccount account = accountThatCanSignIn(userId);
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
    public void resendChallengeCode(String challengeId) {
        long userId = userIdFor(challengeId);
        String cooldownKey = RedisKeys.challengeResendCooldown(challengeId);
        if (!redis.setIfAbsent(cooldownKey, RedisUtil.MARKER, properties.getResendCooldown())) {
            throw new RateLimitedException(RESEND_TOO_SOON, properties.getResendCooldown());
        }
        long resends = redis.increment(RedisKeys.challengeResends(challengeId), properties.getChallengeTtl());
        if (resends > properties.getMaxResends()) {
            throw new RateLimitedException(RESEND_TOO_SOON, properties.getResendCooldown());
        }
        UserAccount account = accountThatCanSignIn(userId);
        String code = newCode();
        store(challengeId, account.getId(), code);
        redis.delete(RedisKeys.challengeWrongCount(challengeId));
        notifier.sendCode(account, code);
    }

    static String attemptsLeft(long left) {
        return WRONG_CODE.formatted(left, left == 1 ? "" : "s");
    }

    private static String newCode() {
        return STATIC_CODE;
    }

    private static String codeHash(String challengeId, String code) {
        return Sha256Hasher.hashSha256(challengeId + SEPARATOR + code);
    }

    private static boolean hashesMatch(String first, String second) {
        return MessageDigest.isEqual(first.getBytes(StandardCharsets.UTF_8), second.getBytes(StandardCharsets.UTF_8));
    }

    /** The challenge no longer applies: expired, already used, or too many wrong codes. */
    private static GoneException challengeGone() {
        return new GoneException(CHALLENGE_GONE);
    }

    private UserAccount accountThatCanSignIn(long userId) {
        return userAccountRepository.findById(userId).filter(UserAccount::canSignIn)
                .orElseThrow(SignInChallengeService::challengeGone);
    }

    /** Saves who the challenge is for and its code's hash; both expire together, a resend restarting the clock. */
    private void store(String challengeId, long userId, String code) {
        redis.set(RedisKeys.challenge(challengeId), String.valueOf(userId), properties.getChallengeTtl());
        redis.set(RedisKeys.challengeCode(challengeId), codeHash(challengeId, code), properties.getChallengeTtl());
    }

    /** The user account an open challenge is for; 410 when it has expired or was used. */
    private long userIdFor(String challengeId) {
        String userId = redis.get(RedisKeys.challenge(challengeId));
        if (userId == null) {
            throw challengeGone();
        }
        return Long.parseLong(userId);
    }
}
