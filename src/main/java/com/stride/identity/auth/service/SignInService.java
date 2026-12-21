package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.LoginOutcome;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.exception.LockedException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Username/password sign-in. A back-office (STAFF) account's password opens a code challenge
 * ({@link SignInChallengeService}); every other account goes straight into a session.
 *
 * <p>An unknown username, a wrong password and an account that can't sign in all get the same
 * response and count towards the same {@link SignInLockout}, so sign-in never reveals which
 * accounts exist. An unknown username is still checked against a fixed hash, so it takes as long
 * as a real one.</p>
 */
@Service
@RequiredArgsConstructor
public class SignInService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;
    private final SignInLockout lockout;
    private final SignInChallengeService challenges;

    /**
     * Checks the username and password and, on success, opens a session directly, or a code challenge for a back-office account.
     *
     * @throws LockedException       423 while sign-in is already locked for this identifier, or when
     *                               an unknown username, a wrong password, or an account that can't
     *                               sign in is the failure that crosses the lockout threshold
     * @throws UnauthorizedException 401 for an unknown username, a wrong password, or an account
     *                               that can't sign in, below the lockout threshold
     */
    public LoginOutcome login(final String username, final String password) {
        Optional<UserAccount> account = userAccountRepository.findByUsername(username);
        String subject = account.map(UserAccount::getId)
                .map(lockout::subjectForAccount)
                .orElseGet(() -> lockout.subjectForIdentifier(username));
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
