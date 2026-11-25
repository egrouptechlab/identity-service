package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.UserStatus;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * User accounts as auth sees them: the sign-in lookups and the password change after a reset or
 * invitation. Other modules use this service, never the access repositories.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAccountService {

    private final UserRepository userRepository;

    /** The account whose username or email is {@code identifier}, ignoring case, retired or not. */
    @Transactional(readOnly = true)
    public Optional<UserAccount> findByUsernameOrEmail(final String identifier) {
        return userRepository.findByUsernameOrEmail(identifier.trim()).map(UserAccountService::toAccount);
    }

    @Transactional(readOnly = true)
    public Optional<UserAccount> findByEmail(final String email) {
        return userRepository.findByEmailIgnoreCase(email.trim()).map(UserAccountService::toAccount);
    }

    @Transactional(readOnly = true)
    public Optional<UserAccount> findById(final int userId) {
        return userRepository.findById(userId).map(UserAccountService::toAccount);
    }

    /**
     * Stores a new password hash after a verified reset or invitation: clears
     * {@code password_change_required}, makes an {@code INVITED} account {@code ACTIVE}, and writes
     * the audit row in the same transaction. Nobody is signed in, so the audit actor is the user.
     */
    @Auditable(payloadIndex = -1, performedByIndex = 0)
    @Transactional
    public void changePassword(final int userId, final String newPasswordHash) {
        User user = userRepository.findById(userId).orElseThrow(() -> new UnauthorizedException(UserMessages.INVALID_CODE));

        user.setPasswordHash(newPasswordHash);
        user.setPasswordChangeRequired(false);
        boolean activating = UserStatus.INVITED.name().equals(user.getStatus());
        if (activating) {
            user.setStatus(UserStatus.ACTIVE.name());
        }
        userRepository.saveAndFlush(user);
        log.info("[USER][Password] password set: userId={}, activated={}", userId, activating);
    }

    private static UserAccount toAccount(final User user) {
        return new UserAccount(user.getId(), user.getUsername(), user.getEmail(), user.getPhoneNumber(),
                user.getPasswordHash(), user.getStatus(), user.isDeleted());
    }
}
