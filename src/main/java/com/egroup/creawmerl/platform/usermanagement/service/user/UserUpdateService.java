package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.SecureTokenGenerator;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateUserDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateUserDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserResponseDto;
import com.egroup.creawmerl.platform.usermanagement.event.UserContactChangedEvent;
import com.egroup.creawmerl.platform.usermanagement.event.UserDisabledEvent;
import com.egroup.creawmerl.platform.usermanagement.event.UserInvitedEvent;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserMapper;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.UserStatus;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.AccessAdministrationService;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * Creates and updates users with transactional audit and account lifecycle events.
 * Access delegation permits account-status changes, but sign-in and contact changes still require
 * grant coverage. A caller cannot disable their own account.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserUpdateService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateUserDto NO_CHANGES = UpdateUserDto.builder().build();

    private final UserRepository userRepository;
    private final PermissionEvaluator permissionEvaluator;
    private final AccessAdministrationService accessAdministrationService;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;

    /** Creates an {@code INVITED} user with no usable password and sends the set-password invitation. */
    @Auditable
    @Transactional
    public UserResponseDto createUser(final CreateUserDto dto) {
        String username = dto.getUsername().trim();
        String email = trimToNull(dto.getEmail());
        requireUnusedIdentifiers(username, email);

        User user = new User();
        user.setFirstName(dto.getFirstName().trim());
        user.setMiddleName(trimToNull(dto.getMiddleName()));
        user.setLastName(dto.getLastName().trim());
        user.setUsername(username);
        user.setPhoneNumber(trimToNull(dto.getPhoneNumber()));
        user.setEmail(email);
        // No shared or default password: a hash of a random secret nobody knows. The user sets
        // their own password with the invitation code, which also makes the account ACTIVE.
        user.setPasswordHash(passwordEncoder.encode(SecureTokenGenerator.generate()));
        user.setPasswordChangeRequired(true);
        user.setStatus(UserStatus.INVITED.name());
        userRepository.saveAndFlush(user);

        log.info("[USER][Create] user created and invited: userId={}", user.getId());
        events.publishEvent(new UserInvitedEvent(user.getId(), user.getEmail(), user.getPhoneNumber()));
        return userMapper.toDtoForViewer(user, CurrentUser.requireId());
    }

    /** Applies a PATCH: only the fields sent change. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public UserResponseDto updateUser(final int userId, final UpdateUserDto dto) {
        return changeUser(userId, dto, null);
    }

    /** Soft-deletes the user, with the same checks as switching it off (USER_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public UserResponseDto deleteUser(final int userId) {
        return changeUser(userId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted user (USER_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public UserResponseDto restoreUser(final int userId) {
        return changeUser(userId, NO_CHANGES, false);
    }

    private UserResponseDto changeUser(final int userId, final UpdateUserDto dto, final Boolean deleted) {
        int callerId = CurrentUser.requireId();
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        UserResponseDto before = userMapper.toDto(user);
        boolean wasEnabled = user.isEnabled();
        boolean wasActive = user.isActive();
        // Before applying the change: the check reads the database, which Hibernate flushes first.
        boolean delegated = accessAdministrationService.isAccessAdministrator() && userId != callerId;
        if (delegated) accessAdministrationService.requireManagedTarget(userId);
        boolean callerCoversTarget = permissionEvaluator.coversAccessOf(userId);
        applyChanges(user, dto);
        if (deleted != null) user.setDeleted(deleted);

        boolean disabling = wasEnabled && !user.isEnabled();
        if (disabling && userId == callerId) {
            throw new ForbiddenException("You can't disable your own account.");
        }
        if (disabling && !callerCoversTarget && !delegated) {
            throw new ForbiddenException("You can't disable an account with more access than your own.");
        }
        if (!wasActive && user.isActive() && !callerCoversTarget && !delegated) {
            throw new ForbiddenException("You can't reactivate an account with more access than your own.");
        }
        // The username, email and phone are where sign-in and reset codes go: changing them for a
        // more privileged user would let the caller reset that user's password and take the account.
        if (signInDetailsChanged(before, user) && userId != callerId && !callerCoversTarget) {
            throw new ForbiddenException("You can't change the sign-in details of an account with more access than your own.");
        }

        userRepository.saveAndFlush(user);
        log.info("[USER][Change] user {}: userId={}, status={}", describeChange(deleted), userId, user.getStatus());
        if (disabling) {
            events.publishEvent(new UserDisabledEvent(userId));
        }
        if (contactChanged(before, user)) {
            events.publishEvent(new UserContactChangedEvent(userId, before.getEmail()));
        }
        return userMapper.toDtoForViewer(user, callerId);
    }

    private void requireUnusedIdentifiers(final String username, final String email) {
        List<FieldErrorDto> clashes = new ArrayList<>();
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            clashes.add(new FieldErrorDto("username", FieldErrorDto.DUPLICATE, UserMessages.USERNAME_TAKEN));
        }
        if (email != null && userRepository.existsByEmailIgnoreCase(email)) {
            clashes.add(new FieldErrorDto("email", FieldErrorDto.DUPLICATE, UserMessages.EMAIL_TAKEN));
        }
        if (!clashes.isEmpty()) {
            throw new ValidationException(ErrorCode.DUPLICATE, "Some details are already in use.", clashes);
        }
    }

    private void applyChanges(final User user, final UpdateUserDto dto) {
        if (dto.getFirstName() != null) user.setFirstName(dto.getFirstName().trim());
        if (dto.getLastName() != null) user.setLastName(dto.getLastName().trim());
        if (dto.getMiddleName() != null) user.setMiddleName(trimToNull(dto.getMiddleName()));
        if (dto.getPhoneNumber() != null) user.setPhoneNumber(trimToNull(dto.getPhoneNumber()));
        if (dto.getStatusDescription() != null) user.setStatusDescription(trimToNull(dto.getStatusDescription()));
        updateUsername(user, dto.getUsername());
        updateEmail(user, dto.getEmail());
        updateStatus(user, dto.getStatus());
    }

    private void updateUsername(final User user, final String username) {
        if (username == null) return;
        String normalized = username.trim();
        if (userRepository.existsByUsernameIgnoreCaseAndIdNot(normalized, user.getId())) {
            throw ValidationException.duplicate("username", UserMessages.USERNAME_TAKEN);
        }
        user.setUsername(normalized);
    }

    private void updateEmail(final User user, final String email) {
        if (email == null) return;
        String normalized = trimToNull(email);
        if (normalized != null && userRepository.existsByEmailIgnoreCaseAndIdNot(normalized, user.getId())) {
            throw ValidationException.duplicate("email", UserMessages.EMAIL_TAKEN);
        }
        user.setEmail(normalized);
    }

    private static void updateStatus(final User user, final RecordStatus status) {
        if (status == null) return;
        if (UserStatus.INVITED.name().equals(user.getStatus()) && status == RecordStatus.ACTIVE) {
            throw ValidationException.field("status", "An invited user becomes active by setting their password.");
        }
        user.setStatus(status.name());
    }

    /** The email or phone, where reset and invitation codes go. */
    private static boolean contactChanged(final UserResponseDto before, final User user) {
        return !Objects.equals(before.getEmail(), user.getEmail()) || !Objects.equals(before.getPhoneNumber(), user.getPhoneNumber());
    }

    private static boolean signInDetailsChanged(final UserResponseDto before, final User user) {
        return !Objects.equals(before.getUsername(), user.getUsername())
                || contactChanged(before, user);
    }
}
