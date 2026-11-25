package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static com.egroup.creawmerl.platform.usermanagement.AccessRows.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@DisplayName("UserUpdateService: creating and editing users (Task 01 §8 items 7 and 8)")
class UserUpdateServiceTest {

    private static final int CALLER = 1;
    private static final int TARGET = 2;

    @Mock
    private UserRepository userRepository;
    @Mock
    private PermissionEvaluator permissionEvaluator;
    @Mock
    private AccessAdministrationService accessAdministrationService;
    @Spy
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ApplicationEventPublisher events;
    @InjectMocks
    private UserUpdateService service;

    @BeforeEach
    void caller() {
        SignedInUser.signIn(CALLER);
    }

    private User target(final String status) {
        User target = user(TARGET, "cynthia.officer");
        target.setStatus(status);
        when(userRepository.findById(TARGET)).thenReturn(Optional.of(target));
        return target;
    }

    private static UpdateUserDto status(final RecordStatus status) {
        return UpdateUserDto.builder()
                .status(status)
                .build();
    }

    @Test
    void delegationCanDisableStrongerDomainUserButCannotTakeOverTheirSignIn() {
        target("ACTIVE");
        when(accessAdministrationService.isAccessAdministrator()).thenReturn(true);
        assertThat(service.updateUser(TARGET, status(RecordStatus.INACTIVE)).getStatus()).isEqualTo("INACTIVE");
        verify(accessAdministrationService).requireManagedTarget(TARGET);

        target("ACTIVE");
        var changeEmail = UpdateUserDto.builder()
                .email("replacement@creaw.org")
                .build();
        assertThatThrownBy(() -> service.updateUser(TARGET, changeEmail)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void delegatedAccountChangesCannotTouchPeerAdministrators() {
        target("ACTIVE");
        when(accessAdministrationService.isAccessAdministrator()).thenReturn(true);
        doThrow(new ForbiddenException("Protected target.")).when(accessAdministrationService).requireManagedTarget(TARGET);
        assertThatThrownBy(() -> service.updateUser(TARGET, status(RecordStatus.INACTIVE))).isInstanceOf(ForbiddenException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("create: INVITED, no known password, password change required, and an invitation event; contacts masked for the caller")
    void create() {
        when(passwordEncoder.encode(anyString())).thenReturn("random-hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> {
            User saved = call.getArgument(0);
            saved.setId(TARGET);
            return saved;
        });

        UserResponseDto created = service.createUser(CreateUserDto.builder()
                .firstName(" Mary ")
                .middleName("")
                .lastName("Njoroge")
                .username("mary.njoroge")
                .phoneNumber("0711908823")
                .email("mary@creaw.org")
                .build());

        assertThat(created.getStatus()).isEqualTo(UserStatus.INVITED.name());
        assertThat(created.isPasswordChangeRequired()).isTrue();
        assertThat(created.getFirstName()).isEqualTo("Mary");
        assertThat(created.getMiddleName()).isNull();
        assertThat(created.getEmail()).isNotEqualTo("mary@creaw.org");
        verify(events).publishEvent(new UserInvitedEvent(TARGET, "mary@creaw.org", "0711908823"));
    }

    @Test
    @DisplayName("usernames and emails already in use, by retired users too, are 422 DUPLICATE naming both fields")
    void duplicates() {
        when(userRepository.existsByUsernameIgnoreCase("CYNTHIA.OFFICER")).thenReturn(true);
        when(userRepository.existsByEmailIgnoreCase("cynthia@creaw.org")).thenReturn(true);

        assertThatThrownBy(() -> service.createUser(CreateUserDto.builder()
                .firstName("C")
                .lastName("O")
                .username("CYNTHIA.OFFICER")
                .email("cynthia@creaw.org")
                .build()))
                .isInstanceOfSatisfying(ValidationException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE);
                    assertThat(e.getErrors()).extracting(error -> error.field()).containsExactly("username", "email");
                });
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a PATCH changes only what is sent: null leaves a field, an empty string clears an optional one")
    void patch() {
        User target = target(RecordStatus.ACTIVE.name());
        target.setMiddleName("Wanjiku");
        when(permissionEvaluator.coversAccessOf(TARGET)).thenReturn(true);

        UserResponseDto updated = service.updateUser(TARGET, UpdateUserDto.builder()
                .firstName("Cyn")
                .middleName("")
                .build());

        assertThat(updated.getFirstName()).isEqualTo("Cyn");
        assertThat(updated.getMiddleName()).isNull();
        assertThat(updated.getLastName()).isEqualTo("Last");
    }

    @Test
    @DisplayName("a new email or phone announces the old email, so codes sent there are cancelled; a rename doesn't")
    void contactChanged() {
        target(RecordStatus.ACTIVE.name());
        when(permissionEvaluator.coversAccessOf(TARGET)).thenReturn(true);

        service.updateUser(TARGET, UpdateUserDto.builder()
                .firstName("Cyn")
                .build());
        verify(events, never()).publishEvent(any(UserContactChangedEvent.class));

        service.updateUser(TARGET, UpdateUserDto.builder()
                .email("cynthia@creaw.org")
                .build());
        verify(events).publishEvent(new UserContactChangedEvent(TARGET, "cynthia.officer@creaw.org"));
    }

    @Test
    @DisplayName("disabling a user ends their sessions after the save")
    void disable() {
        target(RecordStatus.ACTIVE.name());
        when(permissionEvaluator.coversAccessOf(TARGET)).thenReturn(true);

        service.updateUser(TARGET, status(RecordStatus.INACTIVE));

        verify(events).publishEvent(new UserDisabledEvent(TARGET));
    }

    @Test
    @DisplayName("a caller can't disable or delete themselves")
    void selfDisable() {
        User self = user(CALLER, "grace.admin");
        when(userRepository.findById(CALLER)).thenReturn(Optional.of(self));
        when(permissionEvaluator.coversAccessOf(CALLER)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteUser(CALLER))
                .isInstanceOf(ForbiddenException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("deleting a user with more access than the caller → 403, like disabling them")
    void deleteNeedsCoverage() {
        target(RecordStatus.ACTIVE.name());
        when(permissionEvaluator.coversAccessOf(TARGET)).thenReturn(false);

        assertThatThrownBy(() -> service.deleteUser(TARGET)).isInstanceOf(ForbiddenException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a caller can't disable, or reactivate, an account with more access than their own")
    void moreAccess() {
        target(RecordStatus.ACTIVE.name());
        when(permissionEvaluator.coversAccessOf(TARGET)).thenReturn(false);
        assertThatThrownBy(() -> service.updateUser(TARGET, status(RecordStatus.INACTIVE))).isInstanceOf(ForbiddenException.class);

        target(RecordStatus.INACTIVE.name());
        assertThatThrownBy(() -> service.updateUser(TARGET, status(RecordStatus.ACTIVE))).isInstanceOf(ForbiddenException.class);
        verify(events, never()).publishEvent(any());
    }

    @Test
    @DisplayName("a caller can't change the sign-in details of an account with more access, but can rename it")
    void signInDetails() {
        target(RecordStatus.ACTIVE.name());
        when(permissionEvaluator.coversAccessOf(TARGET)).thenReturn(false);

        assertThatThrownBy(() -> service.updateUser(TARGET, UpdateUserDto.builder()
                .email("mine@creaw.org")
                .build()))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.updateUser(TARGET, UpdateUserDto.builder()
                .phoneNumber("0700000000")
                .build()))
                .isInstanceOf(ForbiddenException.class);
        assertThat(service.updateUser(TARGET, UpdateUserDto.builder()
                .firstName("Cynthia")
                .build()).getFirstName())
                .isEqualTo("Cynthia");
    }

    @Test
    @DisplayName("an invited user becomes active only by setting a password")
    void invitedToActive() {
        target(UserStatus.INVITED.name());
        when(permissionEvaluator.coversAccessOf(TARGET)).thenReturn(true);

        assertThatThrownBy(() -> service.updateUser(TARGET, status(RecordStatus.ACTIVE))).isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("a new username or email held by another user is 422 DUPLICATE")
    void duplicateOnUpdate() {
        target(RecordStatus.ACTIVE.name());
        when(permissionEvaluator.coversAccessOf(TARGET)).thenReturn(true);
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("grace.admin@creaw.org", TARGET)).thenReturn(true);

        assertThatThrownBy(() -> service.updateUser(TARGET, UpdateUserDto.builder()
                .email("grace.admin@creaw.org")
                .build()))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
    }

    @Test
    @DisplayName("the saved user is captured with a hash, never a plain password")
    void noPlainPassword() {
        when(passwordEncoder.encode(anyString())).thenReturn("random-hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> {
            User saved = call.getArgument(0);
            saved.setId(TARGET);
            return saved;
        });

        service.createUser(CreateUserDto.builder()
                .firstName("Mary")
                .lastName("Njoroge")
                .username("mary.njoroge")
                .build());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("random-hash");
    }
}
