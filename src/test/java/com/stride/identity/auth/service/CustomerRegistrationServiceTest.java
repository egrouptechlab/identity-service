package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.CustomerRegistrationRequest;
import com.stride.identity.auth.model.CustomerEmailVerification;
import com.stride.identity.auth.model.CustomerProfile;
import com.stride.identity.auth.repository.CustomerEmailVerificationRepository;
import com.stride.identity.auth.repository.CustomerProfileRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.Sha256Hasher;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerRegistrationServiceTest {
    @Mock
    PersonRepository people;
    @Mock
    UserAccountRepository accounts;
    @Mock
    CustomerEmailVerificationRepository verifications;
    @Mock
    CustomerProfileRepository profiles;
    @Mock
    CommunicationOutboxWriter communication;
    @Mock
    PasswordEncoder passwords;
    CustomerRegistrationService service;

    @BeforeEach
    void setup() {
        service = new CustomerRegistrationService(people, accounts, verifications, profiles, communication, passwords,
                Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void createsPendingCustomerAndQueuesVerification() {
        when(people.saveAndFlush(any())).thenAnswer(call -> {
            Person person = call.getArgument(0);
            person.setId(11L);
            return person;
        });
        when(passwords.encode("safe-password-123")).thenReturn("hash");
        when(accounts.saveAndFlush(any())).thenAnswer(call -> {
            UserAccount account = call.getArgument(0);
            account.setId(42L);
            return account;
        });
        var result = service.register(CustomerRegistrationRequest.builder().firstName("Ann").lastName("Lee").email(" Ann@Example.com ").password("safe-password-123").build());

        assertThat(result.getAccountId()).isEqualTo(42L);
        assertThat(result.getStatus()).isEqualTo("PENDING");
        verify(profiles).save(any(CustomerProfile.class));
        ArgumentCaptor<CustomerEmailVerification> code = ArgumentCaptor.forClass(CustomerEmailVerification.class);
        verify(verifications).save(code.capture());
        assertThat(code.getValue().getTokenHash()).hasSize(64);
        assertThat(code.getValue().getExpiresAt()).isEqualTo("2026-12-11T08:00:00");
        verify(communication).requestEmail(startsWith("customer-registration:42:"), eq("ann@example.com"), any());
    }

    @Test
    void refusesToClaimAnExistingPersonsIdentity() {
        when(people.findFirstByEmailAndDeletedFalse("ann@example.com")).thenReturn(Optional.of(new Person()));
        assertThatThrownBy(
                () -> service.register(CustomerRegistrationRequest.builder().firstName("Ann").lastName("Lee").email("ann@example.com").password("safe-password-123").build()))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(communication);
    }

    @Test
    void verificationActivatesOnce() {
        CustomerEmailVerification code = new CustomerEmailVerification();
        code.setUserAccountId(42L);
        code.setExpiresAt(java.time.LocalDateTime.parse("2026-12-11T08:00:00"));
        UserAccount account = new UserAccount();
        account.setUserType("CUSTOMER");
        account.setStatus("PENDING");
        when(verifications.findByTokenHash(Sha256Hasher.hashSha256("code"))).thenReturn(Optional.of(code));
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        service.verifyEmail("code");
        assertThat(account.getStatus()).isEqualTo("ACTIVE");
        assertThat(code.getConsumedAt()).isNotNull();
        assertThatThrownBy(() -> service.verifyEmail("code")).isInstanceOf(ValidationException.class);
    }

    @Test
    void aCodeWhoseAccountIsMissingIsRefusedLikeAnInvalidCode() {
        CustomerEmailVerification code = new CustomerEmailVerification();
        code.setUserAccountId(42L);
        code.setExpiresAt(LocalDateTime.parse("2026-12-11T08:00:00"));
        when(verifications.findByTokenHash(Sha256Hasher.hashSha256("code"))).thenReturn(Optional.of(code));
        when(accounts.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.verifyEmail("code")).isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid or expired");
        assertThat(code.getConsumedAt()).isNull();
    }

    @Test
    void resendDoesNothingForAnUnknownEmailOrDuringTheCooldown() {
        UserAccount account = new UserAccount();
        account.setId(42L);
        account.setUserType("CUSTOMER");
        account.setStatus("PENDING");
        CustomerEmailVerification code = new CustomerEmailVerification();
        code.setLastIssuedAt(LocalDateTime.parse("2026-12-10T07:58:00"));
        when(accounts.findByUsername("nobody@example.com")).thenReturn(Optional.empty());
        when(accounts.findByUsername("ann@example.com")).thenReturn(Optional.of(account));
        when(verifications.findByUserAccountId(42L)).thenReturn(Optional.of(code));

        service.resendVerification("nobody@example.com");
        service.resendVerification("ann@example.com");

        verifyNoInteractions(communication);
    }

    @Test
    void existingMerchantUserEnrollsWithoutAnotherLoginOrPerson() {
        UserAccount account = new UserAccount();
        account.setId(42L);
        account.setUserType("MERCHANT");
        account.setStatus("ACTIVE");
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        var actor = new AccessSession(AccessSession.PrincipalType.USER, 42L, "family");
        var result = service.enroll(actor);
        assertThat(result.getAccountId()).isEqualTo(42L);
        verify(profiles).save(any(CustomerProfile.class));
        verifyNoInteractions(people, communication);
    }

    @Test
    void pendingCustomerCanRequestANewCodeAfterCooldown() {
        UserAccount account = new UserAccount();
        account.setId(42L);
        account.setUserType("CUSTOMER");
        account.setStatus("PENDING");
        CustomerEmailVerification code = new CustomerEmailVerification();
        code.setUserAccountId(42L);
        code.setLastIssuedAt(LocalDateTime.parse("2026-12-10T07:54:00"));
        when(accounts.findByUsername("ann@example.com")).thenReturn(Optional.of(account));
        when(verifications.findByUserAccountId(42L)).thenReturn(Optional.of(code));
        service.resendVerification("Ann@Example.com");
        assertThat(code.getLastIssuedAt()).isEqualTo("2026-12-10T08:00:00");
        verify(communication).requestEmail(startsWith("customer-registration:42:"), eq("ann@example.com"), any());
    }
}
