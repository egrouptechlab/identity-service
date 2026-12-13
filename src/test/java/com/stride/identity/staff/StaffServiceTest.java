package com.stride.identity.staff;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.StaffChannelAccessRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ForbiddenException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class StaffServiceTest {
    @Test
    void createStoresAnActiveAccountAndEmailsItsTemporaryPassword() {
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        PersonRepository people = mock(PersonRepository.class);
        CommunicationOutboxWriter communication = mock(CommunicationOutboxWriter.class);
        PasswordEncoder passwords = mock(PasswordEncoder.class);
        when(accounts.findByUsername("staff.admin")).thenReturn(Optional.empty());
        when(people.findFirstByPhoneNumberAndDeletedFalse("254700000000")).thenReturn(Optional.empty());
        when(people.findFirstByEmailAndDeletedFalse("staff@example.com")).thenReturn(Optional.empty());
        when(people.saveAndFlush(any())).thenAnswer(call -> {
            Person person = call.getArgument(0);
            person.setId(5L);
            return person;
        });
        when(accounts.findByUserTypeAndPersonId("STAFF", 5L)).thenReturn(Optional.empty());
        when(passwords.encode(anyString())).thenReturn("bcrypt-hash");
        when(accounts.saveAndFlush(any())).thenAnswer(call -> {
            UserAccount account = call.getArgument(0);
            account.setId(8L);
            return account;
        });
        when(people.findByIdAndDeletedFalse(5L)).thenAnswer(call -> {
            Person person = new Person();
            person.setId(5L);
            person.setFirstName("Staff");
            person.setLastName("Admin");
            person.setEmail("staff@example.com");
            return Optional.of(person);
        });
        StaffService staff = new StaffService(accounts, people, mock(RoleRepository.class),
                mock(RoleAssignmentRepository.class), mock(StaffChannelAccessRepository.class), mock(AccountSessionControl.class),
                communication, passwords, mock(AuditWriter.class), Clock.systemUTC());

        StaffResponse result = staff.create(new StaffRequests.Create("Staff", null, "Admin", "staff.admin",
                "staff@example.com", "254700000000"), new AccessSession(AccessSession.PrincipalType.USER, 1L, "family"));

        assertThat(result.getStatus()).isEqualTo("ACTIVE");
        assertThat(result.getUsername()).isEqualTo("staff.admin");
        verify(communication).requestEmail(org.mockito.ArgumentMatchers.startsWith("staff-credentials:8"),
                org.mockito.ArgumentMatchers.eq("staff@example.com"),
                org.mockito.ArgumentMatchers.contains("initial password"));
    }

    @Test
    void staffCannotSuspendTheirOwnAccount() {
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        UserAccount account = new UserAccount();
        account.setId(7L);
        account.setUserType("STAFF");
        account.setUpdatedAt(Instant.parse("2026-12-12T08:00:00Z"));
        when(accounts.findById(7L)).thenReturn(Optional.of(account));
        StaffService staff = new StaffService(accounts, mock(PersonRepository.class), mock(RoleRepository.class),
                mock(RoleAssignmentRepository.class), mock(StaffChannelAccessRepository.class), mock(AccountSessionControl.class),
                mock(CommunicationOutboxWriter.class), mock(PasswordEncoder.class), mock(AuditWriter.class), Clock.systemUTC());
        AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 7L, "family");

        assertThatThrownBy(() -> staff.changeStatus(7L,
                new StaffRequests.Status("SUSPENDED", "Security review", account.getUpdatedAt()), actor))
                .isInstanceOf(ForbiddenException.class);
    }
}
