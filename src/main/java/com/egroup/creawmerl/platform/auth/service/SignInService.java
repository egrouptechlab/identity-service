package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.config.AuthProperties;
import com.egroup.creawmerl.platform.auth.dto.LoginChallengeResponseDto;
import com.egroup.creawmerl.platform.auth.dto.TokenPairResponseDto;
import com.egroup.creawmerl.channels.notification.dto.OtpMessage;
import com.egroup.creawmerl.channels.notification.service.NotificationService;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.GoneException;
import com.egroup.creawmerl.shared.exception.LockedException;
import com.egroup.creawmerl.shared.exception.RateLimitedException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.JsonUtils;
import com.egroup.creawmerl.shared.util.Masking;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.egroup.creawmerl.platform.auth.service.AuthMetrics.AuthEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/**
 * Two-step sign-in (Task 01 §4.1): a password opens a challenge and sends a code; only the right
 * code issues tokens.
 *
 * <p><b>Not revealing accounts.</b> An unknown username, an inactive account and a wrong password
 * all get the same 403 and count towards the {@link SignInLockout} the same way. Unknown usernames
 * are checked against a dummy BCrypt hash so they take as long as real ones.</p>
 */
@Slf4j
@Service
public class SignInService {

    static final String WRONG_CODE = "Incorrect code. %d attempt%s left.";
    static final String CHALLENGE_GONE = "This code has expired. Please sign in again.";
    static final String RESEND_TOO_SOON = "Please wait before requesting another code.";

    private final UserAccountService userAccountService;
    private final PasswordEncoder passwordEncoder;
    private final RedisUtil redis;
    private final AuthProperties properties;
    private final OneTimeCodeService oneTimeCodes;
    private final NotificationService notification;
    private final SessionService sessionService;
    private final SignInLockout lockout;
    private final AuthMetrics metrics;
    private final String dummyPasswordHash;

    public SignInService(final UserAccountService userAccountService, final PasswordEncoder passwordEncoder, final RedisUtil redis,
                         final AuthProperties properties, final OneTimeCodeService oneTimeCodes, final NotificationService notification,
                         final SessionService sessionService, final SignInLockout lockout, final AuthMetrics metrics) {
        this.userAccountService = userAccountService;
        this.passwordEncoder = passwordEncoder;
        this.redis = redis;
        this.properties = properties;
        this.oneTimeCodes = oneTimeCodes;
        this.notification = notification;
        this.sessionService = sessionService;
        this.lockout = lockout;
        this.metrics = metrics;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /** An open sign-in challenge: who it is for and the hash of the code that was sent. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Challenge(Integer userId, String codeHash) {
    }

    /**
     * Step 1: checks the password and opens a challenge.
     *
     * @throws LockedException     423 while sign-in is locked for this identifier
     * @throws ForbiddenException  403 for any wrong credential, saying how many attempts are left
     */
    public LoginChallengeResponseDto login(final String username, final String password) {
        Optional<UserAccount> account = userAccountService.findByUsernameOrEmail(username);
        String lockoutSubject = SignInLockout.subjectFor(account, username);
        lockout.requireNotLocked(lockoutSubject);

        String passwordHash = account.map(UserAccount::passwordHash).orElse(dummyPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(password, passwordHash);

        if (account.isEmpty() || !passwordMatches || !account.get().canSignIn()) {
            log.info("[AUTH][Login] sign-in refused: userId={}, knownAccount={}", account.map(UserAccount::id).orElse(null), account.isPresent());
            throw lockout.recordFailure(lockoutSubject);
        }

        lockout.clearFailures(lockoutSubject);
        UserAccount user = account.get();
        String challengeId = UUID.randomUUID().toString();
        String code = oneTimeCodes.generateCode();
        storeChallenge(challengeId, user.id(), code);
        try {
            sendCode(user, code);
        } catch (RuntimeException e) {
            closeChallenge(challengeId, user.id());
            throw e;
        }
        log.info("[AUTH][Login] challenge opened: userId={}", user.id());

        return new LoginChallengeResponseDto(challengeId, Masking.maskPhone(user.phoneNumber()), Masking.maskEmail(user.email()));
    }

    /**
     * Step 2: checks the code; the right one ends the challenge and opens a session.
     *
     * @throws ForbiddenException 403 for a wrong code before the limit
     * @throws GoneException      410 when the challenge expired, was used, or got too many wrong codes
     */
    public TokenPairResponseDto verifyCode(final String challengeId, final String code) {
        Challenge challenge = findChallenge(challengeId);

        if (!oneTimeCodes.matches(code, challenge.codeHash())) {
            long wrongCodes = redis.increment(RedisKeys.challengeWrongCount(challengeId), properties.challengeTtl());
            if (wrongCodes >= properties.maxWrongCodes()) {
                closeChallenge(challengeId, challenge.userId());
                metrics.count(AuthEvent.OTP_EXHAUSTED);
                log.warn("[AUTH][Verify] too many wrong codes, challenge closed: userId={}", challenge.userId());
                throw new GoneException(CHALLENGE_GONE);
            }
            metrics.count(AuthEvent.OTP_WRONG);
            log.info("[AUTH][Verify] wrong code: userId={}, wrongCodes={}", challenge.userId(), wrongCodes);
            throw new ForbiddenException(attemptsLeftMessage(WRONG_CODE, properties.maxWrongCodes() - wrongCodes));
        }

        // Single use: of two requests with the right code, only one consumes the challenge.
        if (redis.getAndDelete(RedisKeys.challenge(challengeId)) == null) {
            throw new GoneException(CHALLENGE_GONE);
        }
        closeChallenge(challengeId, challenge.userId());

        boolean canSignIn = userAccountService.findById(challenge.userId()).map(UserAccount::canSignIn).orElse(false);
        if (!canSignIn) {
            throw new GoneException(CHALLENGE_GONE);
        }
        log.info("[AUTH][Login] signed in: userId={}", challenge.userId());
        return sessionService.openSession(challenge.userId());
    }

    /**
     * Sends a new code for an open challenge, replacing the old one and restarting its validity and
     * wrong-code count.
     *
     * @throws GoneException         410 when the challenge is no longer open
     * @throws RateLimitedException  429 within the cooldown or past the resend limit
     */
    public void resendCode(final String challengeId) {
        Challenge challenge = findChallenge(challengeId);

        if (!redis.setIfAbsent(RedisKeys.challengeResendCooldown(challengeId), RedisUtil.MARKER, properties.resendCooldown())) {
            metrics.count(AuthEvent.OTP_RESEND_LIMITED);
            throw new RateLimitedException(RESEND_TOO_SOON, Math.max(1, redis.ttl(RedisKeys.challengeResendCooldown(challengeId)).toSeconds()));
        }
        long resendCount = redis.increment(RedisKeys.challengeResends(challengeId), properties.challengeTtl());
        if (resendCount > properties.maxResends()) {
            metrics.count(AuthEvent.OTP_RESEND_LIMITED);
            throw new RateLimitedException(RESEND_TOO_SOON, properties.resendCooldown().toSeconds());
        }

        UserAccount user = userAccountService.findById(challenge.userId())
                .filter(UserAccount::canSignIn)
                .orElseThrow(() -> new GoneException(CHALLENGE_GONE));

        String code = oneTimeCodes.generateCode();
        storeChallenge(challengeId, user.id(), code);
        redis.delete(RedisKeys.challengeWrongCount(challengeId));
        try {
            sendCode(user, code);
        } catch (RuntimeException e) {
            // Let the user try again at once rather than wait out the cooldown for a code never sent.
            redis.delete(RedisKeys.challengeResendCooldown(challengeId));
            throw e;
        }
    }

    /** Fills a message's {@code %d attempt%s left}: "1 attempt left", "3 attempts left". */
    static String attemptsLeftMessage(final String template, final long attemptsLeft) {
        return template.formatted(attemptsLeft, attemptsLeft == 1 ? "" : "s");
    }

    private void storeChallenge(final String challengeId, final int userId, final String code) {
        String challengeJson = JsonUtils.toJson(new Challenge(userId, oneTimeCodes.encode(code)));
        redis.set(RedisKeys.challenge(challengeId), challengeJson, properties.challengeTtl());
        redis.addToSet(RedisKeys.userChallenges(userId), challengeId, properties.challengeTtl());
    }

    private Challenge findChallenge(final String challengeId) {
        return Optional.ofNullable(redis.get(RedisKeys.challenge(challengeId)))
                .flatMap(json -> JsonUtils.fromJson(json, Challenge.class))
                .orElseThrow(() -> new GoneException(CHALLENGE_GONE));
    }

    private void closeChallenge(final String challengeId, final Integer userId) {
        redis.delete(RedisKeys.allChallengeKeys(challengeId));
        if (userId != null) {
            redis.removeFromSet(RedisKeys.userChallenges(userId), challengeId);
        }
    }

    /** Sends the code now; a failure is a 503 (ServiceUnavailableException), never a fake success. */
    private void sendCode(final UserAccount user, final String code) {
        var recipient = new OtpMessage.Recipient(user.phoneNumber(), user.email());
        notification.sendOtp(new OtpMessage(recipient, NotificationService.choosePreferredChannel(recipient), code,
                OtpMessage.OtpPurpose.SIGN_IN, properties.challengeTtl()));
    }

}
