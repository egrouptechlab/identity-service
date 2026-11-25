package com.stride.onboarding.auth.service;

import com.stride.onboarding.auth.dto.ChangePasswordRequestDto;
import com.stride.onboarding.auth.model.UserAccount;
import com.stride.onboarding.auth.repository.UserAccountRepository;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.exception.ForbiddenException;
import com.stride.onboarding.shared.exception.NotFoundException;
import com.stride.onboarding.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A signed-in user changes their own password. Every session then ends, so they sign in again. */
@Service
@RequiredArgsConstructor
public class PasswordChangeService {

    static final int MIN_PASSWORD_LENGTH = 12;
    static final int MAX_PASSWORD_LENGTH = 128;

    private final UserAccountRepository userAccountRepository;
    private final SessionService sessionService;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void change(final AccessSession actor, final ChangePasswordRequestDto request) {
        if (!actor.isUser()) {
            throw new ForbiddenException("User sign-in required.");
        }
        UserAccount account = userAccountRepository.findById(actor.principalId())
                .orElseThrow(() -> new NotFoundException("User not found."));
        validateNewPassword(account, request);

        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        account.setPasswordChangeRequired(false);
        userAccountRepository.save(account);
        sessionService.revokeAllSessions(account.getId());
    }

    private void validateNewPassword(final UserAccount account, final ChangePasswordRequestDto request) {
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw ValidationException.field("current_password", "Current password is incorrect.");
        }
        int length = request.newPassword().length();
        if (length < MIN_PASSWORD_LENGTH || length > MAX_PASSWORD_LENGTH) {
            throw ValidationException.field("new_password",
                    "Use a password of " + MIN_PASSWORD_LENGTH + " to " + MAX_PASSWORD_LENGTH + " characters.");
        }
        if (passwordEncoder.matches(request.newPassword(), account.getPasswordHash())) {
            throw ValidationException.field("new_password", "Choose a different password.");
        }
    }
}
