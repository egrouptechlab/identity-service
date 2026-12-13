package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import com.stride.identity.merchant.dto.MerchantUserUpdateRequest;
import com.stride.identity.merchant.mapper.MerchantUserMapper;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.audit.AuditLogRepository;
import com.stride.identity.platform.account.AccountLockoutReader;
import com.stride.identity.platform.organisation.OrganisationPerson;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.exception.ConflictException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MerchantUserServiceTest {
    @Mock MerchantLookup merchantLookup;
    @Mock PersonRepository personRepository;
    @Mock UserAccountRepository userAccountRepository;
    @Mock OrganisationUserRepository organisationUserRepository;
    @Mock OrganisationPersonRepository organisationPersonRepository;
    @Mock RoleRepository roleRepository;
    @Mock RoleAssignmentRepository roleAssignmentRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock MerchantUserCredentialsNotifier credentialsNotifier;
    @Mock AuditWriter auditWriter;
    @Mock AccountSessionControl accountSessions;
    @Mock AccountLockoutReader signInLockout;
    @Mock AuditLogRepository auditLogs;

    MerchantUserService service;
    final AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 1L, "family");

    @BeforeEach void setup() {
        service = new MerchantUserService(merchantLookup, personRepository, userAccountRepository, organisationUserRepository,
                organisationPersonRepository, roleRepository, roleAssignmentRepository, passwordEncoder, credentialsNotifier,
                auditWriter, Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC), accountSessions,
                new MerchantUserMapper(), signInLockout, auditLogs);
        org.mockito.Mockito.lenient().when(auditLogs.findFirstByEntityTypeAndEntityIdAndActionOrderByCreatedAtAscIdAsc(
                anyString(), anyLong(), anyString())).thenReturn(Optional.empty());
    }

    @Test void createActivatesTheNewAccountImmediatelyWithAGeneratedPasswordAndNotifiesByEmail() {
        when(roleRepository.findByCodeInAndDeletedFalse(List.of("MERCHANT_VIEWER"))).thenReturn(List.of(mock(Role.class)));
        when(personRepository.findFirstByEmailAndDeletedFalse("ann@example.com")).thenReturn(Optional.empty());
        when(personRepository.saveAndFlush(any())).thenAnswer(call -> {
            Person person = call.getArgument(0);
            person.setId(7L);
            return person;
        });
        when(userAccountRepository.findByUserTypeAndPersonId("MERCHANT", 7L)).thenReturn(Optional.empty());
        when(userAccountRepository.findByUsername("ann@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("bcrypt-hash");
        when(userAccountRepository.saveAndFlush(any())).thenAnswer(call -> {
            UserAccount account = call.getArgument(0);
            account.setId(99L);
            return account;
        });
        when(userAccountRepository.findById(99L)).thenAnswer(call -> {
            UserAccount account = new UserAccount();
            account.setId(99L);
            account.setPersonId(7L);
            account.setStatus(StatusCodes.ACTIVE);
            return Optional.of(account);
        });
        when(organisationUserRepository.saveAndFlush(any())).thenAnswer(call -> {
            OrganisationUser link = call.getArgument(0);
            link.setId(5L);
            return link;
        });
        when(personRepository.findByIdAndDeletedFalse(7L)).thenAnswer(call -> {
            Person person = new Person();
            person.setId(7L);
            person.setEmail("ann@example.com");
            return Optional.of(person);
        });
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L))
                .thenReturn(List.of());
        var request = new MerchantUserCreateRequest("Ann", null, "Otieno", "ann@example.com", null, "Finance Lead",
                List.of("MERCHANT_VIEWER"));

        service.create(12L, request, actor);

        ArgumentCaptor<UserAccount> savedAccount = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).saveAndFlush(savedAccount.capture());
        assertThat(savedAccount.getValue().getStatus()).isEqualTo(StatusCodes.ACTIVE);
        assertThat(savedAccount.getValue().isPasswordChangeRequired()).isTrue();
        assertThat(savedAccount.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");

        ArgumentCaptor<String> rawPassword = ArgumentCaptor.forClass(String.class);
        verify(passwordEncoder).encode(rawPassword.capture());
        assertThat(rawPassword.getValue()).hasSizeGreaterThanOrEqualTo(12);

        verify(credentialsNotifier).sendCredentials(eq(99L), eq("ann@example.com"), eq(rawPassword.getValue()),
                eq("ann@example.com"), isNull());
    }

    @Test void createNotifiesBySmsWhenThePersonHasAPhoneNumber() {
        when(roleRepository.findByCodeInAndDeletedFalse(List.of("MERCHANT_VIEWER"))).thenReturn(List.of(mock(Role.class)));
        when(personRepository.findFirstByEmailAndDeletedFalse("ann@example.com")).thenReturn(Optional.empty());
        when(personRepository.findFirstByPhoneNumberAndDeletedFalse("254700000000")).thenReturn(Optional.empty());
        when(personRepository.saveAndFlush(any())).thenAnswer(call -> {
            Person person = call.getArgument(0);
            person.setId(7L);
            person.setPhoneNumber("254700000000");
            return person;
        });
        when(userAccountRepository.findByUserTypeAndPersonId("MERCHANT", 7L)).thenReturn(Optional.empty());
        when(userAccountRepository.findByUsername("ann@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("bcrypt-hash");
        when(userAccountRepository.saveAndFlush(any())).thenAnswer(call -> {
            UserAccount account = call.getArgument(0);
            account.setId(99L);
            return account;
        });
        when(userAccountRepository.findById(99L)).thenAnswer(call -> {
            UserAccount account = new UserAccount();
            account.setId(99L);
            account.setPersonId(7L);
            account.setStatus(StatusCodes.ACTIVE);
            return Optional.of(account);
        });
        when(organisationUserRepository.saveAndFlush(any())).thenAnswer(call -> {
            OrganisationUser link = call.getArgument(0);
            link.setId(5L);
            return link;
        });
        when(personRepository.findByIdAndDeletedFalse(7L)).thenAnswer(call -> {
            Person person = new Person();
            person.setId(7L);
            person.setEmail("ann@example.com");
            person.setPhoneNumber("254700000000");
            return Optional.of(person);
        });
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L))
                .thenReturn(List.of());
        var request = new MerchantUserCreateRequest("Ann", null, "Otieno", "ann@example.com", "254700000000",
                "Finance Lead", List.of("MERCHANT_VIEWER"));

        service.create(12L, request, actor);

        verify(credentialsNotifier).sendCredentials(eq(99L), eq("ann@example.com"), anyString(),
                eq("ann@example.com"), eq("254700000000"));
    }

    @Test void createReusingAnExistingAccountNeitherGeneratesAPasswordNorNotifies() {
        when(roleRepository.findByCodeInAndDeletedFalse(List.of("MERCHANT_VIEWER"))).thenReturn(List.of(mock(Role.class)));
        Person existing = new Person();
        existing.setId(7L);
        existing.setEmail("ann@example.com");
        when(personRepository.findFirstByEmailAndDeletedFalse("ann@example.com")).thenReturn(Optional.of(existing));
        UserAccount existingAccount = new UserAccount();
        existingAccount.setId(99L);
        existingAccount.setStatus(StatusCodes.ACTIVE);
        existingAccount.setPersonId(7L);
        when(userAccountRepository.findByUserTypeAndPersonId("MERCHANT", 7L)).thenReturn(Optional.of(existingAccount));
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(existingAccount));
        when(organisationUserRepository.findByOrganisationIdAndUserAccountIdAndDeletedFalse(12L, 99L)).thenReturn(Optional.empty());
        when(organisationUserRepository.saveAndFlush(any())).thenAnswer(call -> {
            OrganisationUser link = call.getArgument(0);
            link.setId(5L);
            return link;
        });
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(existing));
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L))
                .thenReturn(List.of());
        var request = new MerchantUserCreateRequest("Ann", null, "Otieno", "ann@example.com", null, "Finance Lead",
                List.of("MERCHANT_VIEWER"));

        service.create(12L, request, actor);

        verify(userAccountRepository, never()).saveAndFlush(any());
        verifyNoInteractions(passwordEncoder, credentialsNotifier);
    }

    @Test void resendCredentialsRegeneratesThePasswordEndsSessionsAndNotifiesAgain() {
        OrganisationUser link = new OrganisationUser();
        link.setId(5L);
        link.setOrganisationId(12L);
        link.setUserAccountId(99L);
        link.setStatus(StatusCodes.ACTIVE);
        when(organisationUserRepository.findByIdAndOrganisationIdAndDeletedFalse(5L, 12L)).thenReturn(Optional.of(link));
        UserAccount account = new UserAccount();
        account.setId(99L);
        account.setUsername("ann@example.com");
        account.setPersonId(7L);
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account));
        Person person = new Person();
        person.setId(7L);
        person.setEmail("ann@example.com");
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(person));
        when(passwordEncoder.encode(anyString())).thenReturn("new-hash");
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L))
                .thenReturn(List.of());
        when(roleAssignmentRepository.findByUserAccountIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(99L, 12L))
                .thenReturn(List.of());

        service.resendCredentials(12L, 5L, actor);

        assertThat(account.getPasswordHash()).isEqualTo("new-hash");
        assertThat(account.isPasswordChangeRequired()).isTrue();
        verify(accountSessions).endAllSessions(99L);
        verify(credentialsNotifier).sendCredentials(eq(99L), eq("ann@example.com"), anyString(), eq("ann@example.com"), any());
    }

    @Test void resendCredentialsRefusesASuspendedMerchantUser() {
        OrganisationUser link = new OrganisationUser();
        link.setId(5L);
        link.setOrganisationId(12L);
        link.setStatus(StatusCodes.SUSPENDED);
        when(organisationUserRepository.findByIdAndOrganisationIdAndDeletedFalse(5L, 12L)).thenReturn(Optional.of(link));

        assertThatThrownBy(() -> service.resendCredentials(12L, 5L, actor))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(passwordEncoder, credentialsNotifier, accountSessions);
    }

    @Test void refusesAStaleMerchantUserEdit() {
        OrganisationUser link = new OrganisationUser();
        link.setId(5L);
        link.setUpdatedAt(Instant.parse("2026-12-10T08:00:00Z"));
        when(organisationUserRepository.findByIdAndOrganisationIdAndDeletedFalse(5L, 12L))
                .thenReturn(Optional.of(link));

        assertThatThrownBy(() -> service.update(12L, 5L,
                new MerchantUserUpdateRequest(List.of("MERCHANT_ADMIN"), null,
                        Instant.parse("2026-12-10T07:00:00Z")), actor))
                .isInstanceOf(ConflictException.class);
        verifyNoInteractions(roleAssignmentRepository, accountSessions);
    }

    @Test void listReportsTheRealSignInLockout() {
        OrganisationUser link = new OrganisationUser();
        link.setId(5L);
        link.setUserAccountId(99L);
        when(organisationUserRepository.findByOrganisationIdAndDeletedFalseOrderById(12L)).thenReturn(List.of(link));
        UserAccount account = new UserAccount();
        account.setId(99L);
        account.setUsername("ann@example.com");
        account.setPersonId(7L);
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account));
        Person person = new Person();
        person.setId(7L);
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(person));
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L))
                .thenReturn(List.of());
        when(signInLockout.isLocked(99L, "ann@example.com")).thenReturn(true);

        assertThat(service.list(12L).items().getFirst().isLocked()).isTrue();
    }
}
