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
import com.stride.identity.auth.dto.PasswordPolicy;
import com.stride.identity.shared.util.RowVersions;
import java.time.Clock;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Changes a user's password and ends all of their sessions, so every device must sign in again. */
@Service
@RequiredArgsConstructor
public class PasswordChangeService {

    private final UserAccountRepository userAccountRepository;
    private final AccountSessionControl accountSessions;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Transactional
    public void change(final AccessSession actor, final ChangePasswordRequest request) {
        if (!actor.isUser()) {
            throw new ForbiddenException("User sign-in required.");
        }
        UserAccount account = userAccountRepository.findById(actor.getPrincipalId())
                .orElseThrow(() -> new NotFoundException("User not found."));
        validateNewPassword(account, request);

        account.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        account.setPasswordChangeRequired(false);
        account.setUpdatedAt(RowVersions.nextUpdatedAt(account.getUpdatedAt(), clock));
        userAccountRepository.save(account);
        accountSessions.endAllSessions(account.getId());
    }

    private void validateNewPassword(final UserAccount account, final ChangePasswordRequest request) {
        if (!passwordEncoder.matches(request.getCurrentPassword(), account.getPasswordHash())) {
            throw ValidationException.field("currentPassword", "Current password is incorrect.");
        }
        int length = request.getNewPassword().length();
        if (length < PasswordPolicy.MIN_LENGTH || length > PasswordPolicy.MAX_LENGTH) {
            throw ValidationException.field("newPassword",
                    "Use a password of " + PasswordPolicy.MIN_LENGTH + " to " + PasswordPolicy.MAX_LENGTH + " characters.");
        }
        if (passwordEncoder.matches(request.getNewPassword(), account.getPasswordHash())) {
            throw ValidationException.field("newPassword", "Choose a different password.");
        }
    }
}
