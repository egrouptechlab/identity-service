package com.stride.onboarding.auth.service;

import com.stride.onboarding.auth.dto.TokenPairResponseDto;
import com.stride.onboarding.auth.model.UserAccount;
import com.stride.onboarding.auth.repository.UserAccountRepository;
import com.stride.onboarding.shared.exception.ForbiddenException;
import com.stride.onboarding.shared.exception.LockedException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Direct username/password sign-in straight into a session: no code challenge, since this round's
 * design has no notification dependency to send one (ported in shape from the legacy MERL
 * {@code SignInService}, minus its OTP step — see the design doc's Non-goals).
 *
 * <p><b>Not revealing accounts.</b> An unknown username, a wrong password and an account that can't
 * sign in all draw the same 403 and count against the same {@link SignInLockout} failure streak —
 * {@link SignInLockout#recordFailure} decides the response for all three the same way, so the
 * attempt that happens to cross the lockout threshold reports 423 immediately rather than waiting
 * for the next attempt's {@link SignInLockout#requireNotLocked} to catch it. An unknown username is
 * still compared against a fixed bcrypt hash so the response takes as long as a real account's
 * would.</p>
 */
@Service("onboardingSignInService")
@RequiredArgsConstructor
public class SignInService {

    /**
     * A fixed, valid bcrypt hash of a value no real account has. It isn't a saved password's hash;
     * it only exists so an unknown username still has something to run through
     * {@code passwordEncoder.matches()}, so the wasted comparison costs as much time as a real one
     * (see the class javadoc).
     */
    private static final String DUMMY_PASSWORD_HASH = "$2a$10$PdvS5nUvShXa3sMNgFnBJOASHJOS49JQWbl0h2bJhQ52CUenj.kCG";

    private final UserAccountRepository userAccountRepository;

    private final PasswordEncoder passwordEncoder;

    private final SessionService sessionService;
    private final SignInLockout lockout;

    /**
     * Checks the username and password and, on success, opens a session directly.
     *
     * @throws LockedException    423 while sign-in is already locked for this identifier, or when
     *                            an unknown username, a wrong password, or an account that can't
     *                            sign in is the failure that crosses the lockout threshold
     * @throws ForbiddenException 403 for an unknown username, a wrong password, or an account that
     *                            can't sign in, below the lockout threshold
     */
    public TokenPairResponseDto login(final String username, final String password) {
        Optional<UserAccount> account = userAccountRepository.findByUsername(username);
        String subject = lockout.subjectFor(account.map(UserAccount::getId).orElse(null), username);
        lockout.requireNotLocked(subject);

        String passwordHash = account.map(UserAccount::getPasswordHash).orElse(DUMMY_PASSWORD_HASH);
        boolean passwordMatches = passwordEncoder.matches(password, passwordHash);

        if (account.isEmpty() || !passwordMatches || !account.get().canSignIn()) {
            throw lockout.recordFailure(subject);
        }

        lockout.clearFailures(subject);
        TokenPairResponseDto pair = sessionService.openSession(account.get().getId());
        return new TokenPairResponseDto(pair.accessToken(), pair.accessExpireAt(), pair.refreshToken(), pair.refreshExpireAt(),
                account.get().isPasswordChangeRequired());
    }
}
