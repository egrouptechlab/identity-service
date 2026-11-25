package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.config.AuthProperties;
import com.egroup.creawmerl.platform.auth.dto.PasswordResetResponseDto;
import com.egroup.creawmerl.channels.notification.dto.OtpMessage;
import com.egroup.creawmerl.channels.notification.service.NotificationService;
import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.RateLimitedException;
import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.Masking;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import com.egroup.creawmerl.platform.auth.service.AuthMetrics.AuthEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Forgot-password, and the set-password invitation for new users (Task 01 §4.3).
 *
 * <ul>
 *     <li><b>Same for every email.</b> A request stores an entry and builds the same response
 *     whether or not the email is registered; for an unknown email the entry has no user, so no
 *     code can ever confirm it. Delivery runs after the commit, and a delivery failure goes to
 *     monitoring only.</li>
 *     <li><b>Requests are limited</b> per email, registered or not: one a minute and five an hour.
 *     Each request issues a new code with a fresh attempt count, so without the limit the codes
 *     could be guessed five at a time, and each request costs a message.</li>
 *     <li><b>Codes.</b> Random, stored as a BCrypt hash, 30 minutes, five wrong attempts invalidate
 *     the code. Verify marks the entry verified; confirm checks it again and consumes it with one
 *     atomic get-and-delete.</li>
 *     <li><b>After a reset.</b> The new hash is stored with its audit row, every session and open
 *     challenge is revoked, and the sign-in lockout is cleared.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    static final String PASSWORD_REUSED_MESSAGE = "Choose a password you have not used before.";
    static final String RESET_TOO_SOON = "Please wait before requesting another code.";

    private final UserAccountService userAccountService;
    private final PasswordEncoder passwordEncoder;
    private final RedisUtil redis;
    private final AuthProperties properties;
    private final OneTimeCodeService oneTimeCodes;
    private final NotificationService notification;
    private final SessionService sessionService;
    private final SignInLockout lockout;
    private final ResetCodeStore resetCodes;
    private final AuthMetrics metrics;

    /** @throws RateLimitedException 429 within the cooldown or past the hourly limit, the same for every email */
    public PasswordResetResponseDto requestReset(final String email) {
        requireResetRequestAllowed(Hashing.hashIdentifier(email));
        Optional<UserAccount> account = userAccountService.findByEmail(email)
                .filter(UserAccount::canResetPassword);
        String code = oneTimeCodes.generateCode();
        Instant expiresAt = resetCodes.store(email, account.map(UserAccount::id).orElse(null), code);

        account.ifPresent(user -> notification.sendOtpAfterCommit(buildMessage(user.phoneNumber(), user.email(), code,
                OtpMessage.OtpPurpose.PASSWORD_RESET)));

        return new PasswordResetResponseDto(Masking.GENERIC_PHONE, expiresAt);
    }

    /**
     * Checks the code and marks the reset verified, so confirm can follow.
     *
     * @throws UnauthorizedException 401 for an invalid, expired, unknown or exhausted code
     */
    public void verifyCode(final String email, final String code) {
        resetCodes.markVerified(email, resetCodes.findMatching(email, code));
    }

    /**
     * @throws ValidationException   422 {@code PASSWORD_TOO_WEAK} or {@code PASSWORD_REUSED}; the code stays usable
     * @throws UnauthorizedException 401 for an invalid, unverified or already used code
     */
    public void confirmReset(final String email, final String code, final String newPassword) {
        PasswordPolicy.validate(newPassword, "newPassword");

        ResetCodeStore.ResetEntry entry = resetCodes.findMatching(email, code);
        if (!entry.verified()) {
            throw new UnauthorizedException(UserMessages.INVALID_CODE);
        }

        UserAccount user = userAccountService.findById(entry.userId())
                .filter(UserAccount::canResetPassword)
                .orElseThrow(() -> new UnauthorizedException(UserMessages.INVALID_CODE));
        if (passwordEncoder.matches(newPassword, user.passwordHash())) {
            throw new ValidationException(ErrorCode.PASSWORD_REUSED, PASSWORD_REUSED_MESSAGE,
                    List.of(new FieldErrorDto("newPassword", "PASSWORD_REUSED", PASSWORD_REUSED_MESSAGE)));
        }

        resetCodes.consume(email);

        userAccountService.changePassword(user.id(), passwordEncoder.encode(newPassword));

        sessionService.revokeAllSessions(user.id());
        lockout.unlock(user);
        metrics.count(AuthEvent.RESET_COMPLETED);
        log.info("[AUTH][Reset] password changed: userId={}", user.id());
    }

    /**
     * Starts the set-password flow for a new user: a 30-minute code, confirmed through
     * {@code /auth/password-reset/confirm}. Called inside the user-creation transaction (through
     * {@link UserEventListener}), so a failure to store the code rolls the creation back; the code
     * is sent once that transaction commits.
     */
    public void sendInvitation(final int userId, final String email, final String phoneNumber) {
        if (email == null || email.isBlank()) {
            // The set-password flow is keyed by email (open question: invitations without an email).
            log.warn("[AUTH][Invite] user has no email, so no invitation was sent: userId={}", userId);
            metrics.count(AuthEvent.INVITATION_SKIPPED);
            return;
        }
        String code = oneTimeCodes.generateCode();
        resetCodes.store(email, userId, code);
        notification.sendOtpAfterCommit(buildMessage(phoneNumber, email, code, OtpMessage.OtpPurpose.INVITATION));
        log.info("[AUTH][Invite] invitation sent: userId={}", userId);
    }

    private void requireResetRequestAllowed(final String emailHash) {
        String cooldownKey = RedisKeys.passwordResetCooldown(emailHash);
        if (!redis.setIfAbsent(cooldownKey, RedisUtil.MARKER, properties.resetRequestCooldown())) {
            metrics.count(AuthEvent.RESET_REQUEST_LIMITED);
            throw new RateLimitedException(RESET_TOO_SOON, Math.max(1, redis.ttl(cooldownKey).toSeconds()));
        }
        String requestsKey = RedisKeys.passwordResetRequests(emailHash);
        if (redis.increment(requestsKey, properties.resetRequestWindow()) > properties.maxResetRequests()) {
            metrics.count(AuthEvent.RESET_REQUEST_LIMITED);
            throw new RateLimitedException(RESET_TOO_SOON, Math.max(1, redis.ttl(requestsKey).toSeconds()));
        }
    }

    /** Cancels the reset or invitation code pending for {@code email}, if any. */
    public void cancelReset(final String email) {
        if (email == null) return;
        resetCodes.cancel(email);
        log.info("[AUTH][Reset] pending code cancelled after a contact change");
    }

    private OtpMessage buildMessage(final String phone, final String email, final String code, final OtpMessage.OtpPurpose purpose) {
        var recipient = new OtpMessage.Recipient(phone, email);
        return new OtpMessage(recipient, NotificationService.choosePreferredChannel(recipient), code, purpose, properties.resetCodeTtl());
    }
}
