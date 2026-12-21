package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.TokenPairResponse;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.LockedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Service-layer tests for {@link SignInService}: direct username/password sign-in, the uniform
 * failure message that hides which part of the credential was wrong, and the lockout/session
 * wiring around it (Task 6 of the Central Authentication plan).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SignInService: direct username/password sign-in")
class SignInServiceTest {

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private SessionService sessionService;

    @Mock
    private SignInLockout lockout;

    @Mock
    private SignInChallengeService challenges;

    private SignInService signInService;

    @BeforeEach
    void setUp() {
        signInService = new SignInService(userAccountRepository, passwordEncoder, sessionService, lockout, challenges);
    }

    @Test
    void rejectsAnUnknownUsernameWithTheSameMessageAsAWrongPassword() {
        when(userAccountRepository.findByUsername("ghost")).thenReturn(Optional.empty());
        when(passwordEncoder.matches(any(), any())).thenReturn(false);
        when(lockout.subjectForIdentifier("ghost")).thenReturn("ghost-subject");
        when(lockout.recordFailure("ghost-subject")).thenReturn(new ForbiddenException("Incorrect username or password."));

        assertThatThrownBy(() -> signInService.login("ghost", "whatever"))
            .isInstanceOf(ForbiddenException.class)
            .hasMessageContaining("Incorrect username or password");
        verify(lockout).recordFailure("ghost-subject");
    }

    @Test
    void rejectsARightUsernameWrongPasswordTheSameWay() {
        var account = activeAccount("alice", "hashed");
        when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);
        when(lockout.recordFailure(any())).thenReturn(new ForbiddenException("Incorrect username or password."));

        assertThatThrownBy(() -> signInService.login("alice", "wrong")).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void rejectsEvenTheRightPasswordWhileLockedOut() {
        var account = activeAccount("alice", "hashed");
        when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(account));
        doThrow(new LockedException("locked")).when(lockout).requireNotLocked(any());

        assertThatThrownBy(() -> signInService.login("alice", "right")).isInstanceOf(LockedException.class);
        verifyNoInteractions(passwordEncoder, sessionService);
    }

    @Test
    void opensASessionAndClearsFailuresOnTheRightPassword() {
        var account = activeAccount("alice", "hashed"); // account.id() == 7L
        when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("right", "hashed")).thenReturn(true);
        when(lockout.subjectForAccount(7L)).thenReturn("account-subject");
        when(sessionService.openSession(account)).thenReturn(aTokenPair());

        var result = signInService.login("alice", "right");

        assertThat(result).isEqualTo(aTokenPair());
        verify(lockout).clearFailures("account-subject");
    }

    @Test
    void rejectsAKnownAccountThatCannotSignIn() {
        var account = accountWithStatus("alice", "hashed", "SUSPENDED"); // canSignIn() == false
        when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("right", "hashed")).thenReturn(true);
        when(lockout.recordFailure(any())).thenReturn(new ForbiddenException("Incorrect username or password."));

        assertThatThrownBy(() -> signInService.login("alice", "right")).isInstanceOf(ForbiddenException.class);
    }

    /** {@code id} is always 7 here, matching the stubs above that key off that account id. */
    private static UserAccount activeAccount(final String username, final String passwordHash) {
        return accountWithStatus(username, passwordHash, "ACTIVE");
    }

    private static UserAccount accountWithStatus(final String username, final String passwordHash, final String status) {
        UserAccount account = new UserAccount();
        ReflectionTestUtils.setField(account, "id", 7L);
        ReflectionTestUtils.setField(account, "username", username);
        ReflectionTestUtils.setField(account, "passwordHash", passwordHash);
        ReflectionTestUtils.setField(account, "status", status);
        return account;
    }

    private static TokenPairResponse aTokenPair() {
        return TokenPairResponse.builder()
                .accessToken("access-token").accessExpireAt(Instant.parse("2026-11-22T08:00:00Z"))
                .refreshToken("refresh-token").refreshExpireAt(Instant.parse("2026-11-29T08:00:00Z"))
                .build();
    }
}
