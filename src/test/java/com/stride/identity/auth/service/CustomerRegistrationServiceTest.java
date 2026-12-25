package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.CustomerRegistrationRequest;
import com.stride.identity.platform.reference.AccountStatus;
import com.stride.identity.auth.model.CustomerEmailVerification;
import com.stride.identity.auth.model.CustomerProfile;
import com.stride.identity.auth.repository.CustomerEmailVerificationRepository;
import com.stride.identity.auth.repository.CustomerProfileRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.Gender;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonMapper;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.person.PersonService;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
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
    CountryRepository countries;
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
        service = new CustomerRegistrationService(new PersonService(people, new PersonMapper()), countries, accounts, verifications, profiles, communication, passwords,
                Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void createsPendingCustomerAndQueuesVerification() {
        kenyaIsSupported();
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
        var result = service.register(registration().email(" Ann@Example.com ").idNumber(" 3000 0001 ").build());

        assertThat(result.getAccountId()).isEqualTo(42L);
        assertThat(result.getStatus()).isEqualTo("PENDING");
        ArgumentCaptor<Person> saved = ArgumentCaptor.forClass(Person.class);
        verify(people).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("ann@example.com");
        assertThat(saved.getValue().getPhoneNumber()).isEqualTo("254712345678");
        assertThat(saved.getValue().getGender()).isEqualTo("FEMALE");
        assertThat(saved.getValue().getIdCountryCode()).isEqualTo("KE");
        assertThat(saved.getValue().getIdType()).isEqualTo("NATIONAL_ID");
        assertThat(saved.getValue().getIdNumber()).isEqualTo("30000001");
        verify(profiles).save(any(CustomerProfile.class));
        ArgumentCaptor<CustomerEmailVerification> code = ArgumentCaptor.forClass(CustomerEmailVerification.class);
        verify(verifications).save(code.capture());
        assertThat(code.getValue().getTokenHash()).hasSize(64);
        assertThat(code.getValue().getExpiresAt()).isEqualTo("2026-12-11T08:00:00");
        verify(communication).requestEmail(startsWith("customer-registration:42:"), eq("ann@example.com"), any());
    }

    @Test
    void refusesToClaimAnExistingPersonsEmailPhoneOrIdDocument() {
        kenyaIsSupported();
        Optional<Person> existing = Optional.of(new Person());

        when(people.findFirstByIdCountryCodeAndIdTypeAndIdNumberAndDeletedFalse("KE", "NATIONAL_ID", "30000001")).thenReturn(existing);
        assertRefusedWith("ID number is already registered");
        when(people.findFirstByPhoneNumberAndDeletedFalse("254712345678")).thenReturn(existing);
        assertRefusedWith("Phone number is already registered");
        when(people.findFirstByEmailAndDeletedFalse("ann@example.com")).thenReturn(existing);
        assertRefusedWith("Email is already registered");

        verify(people, never()).saveAndFlush(any());
        verifyNoInteractions(communication);
    }

    @Test
    void refusesAnUnsupportedCountryOrIdType() {
        assertThatThrownBy(() -> service.register(registration().countryCode("ZZ").build()))
                .isInstanceOf(ValidationException.class).hasMessageContaining("Choose a supported country");
        kenyaIsSupported();
        assertThatThrownBy(() -> service.register(registration().idType("LIBRARY_CARD").build()))
                .isInstanceOf(ValidationException.class).hasMessageContaining("Choose a supported ID type");
        verifyNoInteractions(people, communication);
    }

    private void assertRefusedWith(String message) {
        assertThatThrownBy(() -> service.register(registration().build()))
                .isInstanceOf(ValidationException.class).hasMessageContaining(message);
    }

    private void kenyaIsSupported() {
        when(countries.findByCountryCodeAndDeletedFalse("KE")).thenReturn(Optional.of(mock(Country.class)));
    }

    private static CustomerRegistrationRequest.CustomerRegistrationRequestBuilder registration() {
        return CustomerRegistrationRequest.builder().firstName("Ann").lastName("Lee").email("ann@example.com")
                .phoneNumber("254712345678").gender(Gender.FEMALE).countryCode("KE").idType("NATIONAL_ID").idNumber("30000001")
                .password("safe-password-123");
    }

    @Test
    void verificationActivatesOnce() {
        CustomerEmailVerification code = new CustomerEmailVerification();
        code.setUserAccountId(42L);
        code.setExpiresAt(java.time.LocalDateTime.parse("2026-12-11T08:00:00"));
        UserAccount account = new UserAccount();
        account.setUserType("CUSTOMER");
        account.setStatus(AccountStatus.PENDING);
        when(verifications.findByTokenHash(Sha256Hasher.hashSha256("code"))).thenReturn(Optional.of(code));
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        service.verifyEmail("code");
        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIVE);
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
        account.setStatus(AccountStatus.PENDING);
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
        account.setStatus(AccountStatus.ACTIVE);
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        var actor = new AccessSession(PrincipalType.USER, 42L, "family");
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
        account.setStatus(AccountStatus.PENDING);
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
