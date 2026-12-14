package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.LoginOutcome;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.LockedException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Username/password sign-in. A back-office (STAFF) account's password opens a code challenge
 * ({@link SignInChallengeService}); every other account goes straight into a session. Customer accounts must first confirm
 * their email and become ACTIVE; a new merchant user signs in with its generated password right
 * away, flagged to change it before its roles take effect.
 *
 * <p><b>Not revealing accounts.</b> An unknown username, a wrong password and an account that can't
 * sign in all draw the same 403 and count against the same {@link SignInLockout} failure streak —
 * {@link SignInLockout#recordFailure} decides the response for all three the same way, so the
 * attempt that happens to cross the lockout threshold reports 423 immediately rather than waiting
 * for the next attempt's {@link SignInLockout#requireNotLocked} to catch it. An unknown username is
 * still compared against a fixed bcrypt hash so the response takes as long as a real account's
 * would.</p>
 */
@Service
@RequiredArgsConstructor
public class SignInService {

    /**
     * A fixed, valid bcrypt hash of a value no real account has. It isn't a saved password's hash;
     * it only exists so an unknown username still has something to run through
     * {@code passwordEncoder.matches()}, so the wasted comparison costs as much time as a real one
     * (see the class javadoc).
     */

    private final UserAccountRepository userAccountRepository;

    private final PasswordEncoder passwordEncoder;

    private final SessionService sessionService;
    private final SignInLockout lockout;
    private final SignInChallengeService challenges;

    /**
     * Checks the username and password and, on success, opens a session directly, or a code challenge for a back-office account.
     *
     * @throws LockedException    423 while sign-in is already locked for this identifier, or when
     *                            an unknown username, a wrong password, or an account that can't
     *                            sign in is the failure that crosses the lockout threshold
     * @throws ForbiddenException 403 for an unknown username, a wrong password, or an account that
     *                            can't sign in, below the lockout threshold
     */
    public LoginOutcome login(final String username, final String password) {
        Optional<UserAccount> account = userAccountRepository.findByUsername(username);
        String subject = lockout.subjectFor(account.map(UserAccount::getId).orElse(null), username);
        lockout.requireNotLocked(subject);

        String passwordHash = account.map(UserAccount::getPasswordHash).orElse(TimingSafeHash.NO_MATCH);
        boolean passwordMatches = passwordEncoder.matches(password, passwordHash);

        if (account.isEmpty() || !passwordMatches || !account.get().canSignIn()) {
            throw lockout.recordFailure(subject);
        }

        lockout.clearFailures(subject);
        // Back-office accounts need a second step: the password only opens a challenge.
        if (account.get().isBackOffice()) {
            return challenges.open(account.get());
        }
        return sessionService.openSession(account.get());
    }
}
