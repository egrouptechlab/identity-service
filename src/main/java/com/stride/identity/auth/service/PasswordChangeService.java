package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.ChangePasswordRequest;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Changes a user's password and queues revocation of their sessions with that write. */
@Service
@RequiredArgsConstructor
public class PasswordChangeService {

    static final int MIN_PASSWORD_LENGTH = 12;
    static final int MAX_PASSWORD_LENGTH = 128;

    private final UserAccountRepository userAccountRepository;
    private final AccountSessionControl accountSessions;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void change(final AccessSession actor, final ChangePasswordRequest request) {
        if (!actor.isUser()) {
            throw new ForbiddenException("User sign-in required.");
        }
        UserAccount account = userAccountRepository.findById(actor.principalId())
                .orElseThrow(() -> new NotFoundException("User not found."));
        validateNewPassword(account, request);

        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        account.setPasswordChangeRequired(false);
        userAccountRepository.save(account);
        accountSessions.endAllSessions(account.getId());
    }

    private void validateNewPassword(final UserAccount account, final ChangePasswordRequest request) {
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw ValidationException.field("currentPassword", "Current password is incorrect.");
        }
        int length = request.newPassword().length();
        if (length < MIN_PASSWORD_LENGTH || length > MAX_PASSWORD_LENGTH) {
            throw ValidationException.field("newPassword",
                    "Use a password of " + MIN_PASSWORD_LENGTH + " to " + MAX_PASSWORD_LENGTH + " characters.");
        }
        if (passwordEncoder.matches(request.newPassword(), account.getPasswordHash())) {
            throw ValidationException.field("newPassword", "Choose a different password.");
        }
    }
}
