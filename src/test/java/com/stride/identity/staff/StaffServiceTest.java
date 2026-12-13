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
                communication, passwords, mock(AuditWriter.class), Clock.systemUTC(), mock(com.stride.identity.platform.account.AccountLockoutReader.class), mock(com.stride.identity.platform.audit.AuditCreations.class), mock(com.stride.identity.platform.account.AccountDirectory.class));

        StaffResponse result = staff.create(StaffRequests.Create.builder().firstName("Staff").lastName("Admin").username("staff.admin").email("staff@example.com").phoneNumber("254700000000").build(), new AccessSession(AccessSession.PrincipalType.USER, 1L, "family"));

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
                mock(CommunicationOutboxWriter.class), mock(PasswordEncoder.class), mock(AuditWriter.class), Clock.systemUTC(), mock(com.stride.identity.platform.account.AccountLockoutReader.class), mock(com.stride.identity.platform.audit.AuditCreations.class), mock(com.stride.identity.platform.account.AccountDirectory.class));
        AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 7L, "family");

        assertThatThrownBy(() -> staff.changeStatus(7L,
                StaffRequests.Status.builder().status("SUSPENDED").reason("Security review").updatedAt(account.getUpdatedAt()).build(), actor))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void listShowsLockoutPasswordStateCreatorAndPermissionsForOnePageFromSql() {
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        PersonRepository people = mock(PersonRepository.class);
        RoleAssignmentRepository assignments = mock(RoleAssignmentRepository.class);
        com.stride.identity.platform.account.AccountLockoutReader lockout = mock(com.stride.identity.platform.account.AccountLockoutReader.class);
        com.stride.identity.platform.audit.AuditCreations creations = mock(com.stride.identity.platform.audit.AuditCreations.class);
        com.stride.identity.platform.account.AccountDirectory directory = mock(com.stride.identity.platform.account.AccountDirectory.class);
        UserAccount locked = staffAccount(8L, 5L, "ann.locked", true);
        UserAccount open = staffAccount(9L, 6L, "ben.open", false);
        when(accounts.findAll(org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<UserAccount>>any(),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(java.util.List.of(locked, open),
                        org.springframework.data.domain.PageRequest.of(0, 25), 2));
        when(accounts.countByStatus("STAFF")).thenReturn(java.util.List.of(new com.stride.identity.shared.dto.StatusCount() {
            public String getStatus() { return "ACTIVE"; }
            public long getTotal() { return 2; }
        }));
        when(people.findByIdAndDeletedFalse(5L)).thenReturn(Optional.of(person(5L, "Ann")));
        when(people.findByIdAndDeletedFalse(6L)).thenReturn(Optional.of(person(6L, "Ben")));
        when(lockout.isLocked(8L, "ann.locked")).thenReturn(true);
        com.stride.identity.platform.accesscontrol.Role role = mock(com.stride.identity.platform.accesscontrol.Role.class);
        com.stride.identity.platform.accesscontrol.Permission permission = mock(com.stride.identity.platform.accesscontrol.Permission.class);
        when(permission.getCode()).thenReturn("psp.audit.view");
        when(role.getCode()).thenReturn("STAFF_ADMIN");
        when(role.getPermissions()).thenReturn(java.util.Set.of(permission));
        com.stride.identity.platform.accesscontrol.RoleAssignment assignment = new com.stride.identity.platform.accesscontrol.RoleAssignment();
        assignment.setRole(role);
        when(assignments.findByUserAccountIdAndDeletedFalseAndRole_DeletedFalse(8L)).thenReturn(java.util.List.of(assignment));
        com.stride.identity.platform.audit.AuditLog created = new com.stride.identity.platform.audit.AuditLog();
        created.setUserAccountId(1L);
        created.setEntityId(8L);
        created.setCreatedAt(Instant.parse("2026-12-01T08:00:00Z"));
        when(creations.firstByEntity("user_account", java.util.List.of(8L, 9L), com.stride.identity.platform.audit.AuditAction.STAFF_CREATED))
                .thenReturn(java.util.Map.of(8L, created));
        when(directory.fullNames(java.util.List.of(1L))).thenReturn(java.util.Map.of(1L, "Root Admin"));
        StaffService staff = new StaffService(accounts, people, mock(RoleRepository.class), assignments,
                mock(StaffChannelAccessRepository.class), mock(AccountSessionControl.class), mock(CommunicationOutboxWriter.class),
                mock(PasswordEncoder.class), mock(AuditWriter.class), Clock.systemUTC(), lockout, creations, directory);

        var page = staff.list(StaffListFilter.builder().build());

        assertThat(page.items()).hasSize(2).first().satisfies(row -> {
            assertThat(row.getUsername()).isEqualTo("ann.locked");
            assertThat(row.isLocked()).isTrue();
            assertThat(row.isPasswordChangeRequired()).isTrue();
            assertThat(row.getPermissions()).containsExactly("psp.audit.view");
            assertThat(row.getCreatedBy()).isEqualTo(StaffResponse.Actor.builder().id(1L).name("Root Admin")
                    .at(Instant.parse("2026-12-01T08:00:00Z")).build());
        });
        assertThat(page.items().get(1).isLocked()).isFalse();
        assertThat(page.totals()).containsEntry("ACTIVE", 2L);
        org.mockito.Mockito.verify(accounts, org.mockito.Mockito.never()).findByUserType("STAFF");
    }

    @Test
    void listRefusesAnUnindexedSortBeforeQuerying() {
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        StaffService staff = new StaffService(accounts, mock(PersonRepository.class), mock(RoleRepository.class),
                mock(RoleAssignmentRepository.class), mock(StaffChannelAccessRepository.class), mock(AccountSessionControl.class),
                mock(CommunicationOutboxWriter.class), mock(PasswordEncoder.class), mock(AuditWriter.class), Clock.systemUTC(),
                mock(com.stride.identity.platform.account.AccountLockoutReader.class),
                mock(com.stride.identity.platform.audit.AuditCreations.class),
                mock(com.stride.identity.platform.account.AccountDirectory.class));

        assertThatThrownBy(() -> staff.list(StaffListFilter.builder().sort("name:asc").build()))
                .isInstanceOf(com.stride.identity.shared.exception.ValidationException.class);
        org.mockito.Mockito.verifyNoInteractions(accounts);
    }

    private static UserAccount staffAccount(long id, long personId, String username, boolean passwordChangeRequired) {
        UserAccount account = new UserAccount();
        account.setId(id);
        account.setPersonId(personId);
        account.setUserType("STAFF");
        account.setUsername(username);
        account.setStatus("ACTIVE");
        account.setPasswordChangeRequired(passwordChangeRequired);
        account.setCreatedAt(Instant.parse("2026-12-01T08:00:00Z"));
        account.setUpdatedAt(Instant.parse("2026-12-02T08:00:00Z"));
        return account;
    }

    private static Person person(long id, String firstName) {
        Person person = new Person();
        person.setId(id);
        person.setFirstName(firstName);
        person.setLastName("Staff");
        return person;
    }
}
