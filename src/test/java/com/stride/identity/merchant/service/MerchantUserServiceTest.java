package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import com.stride.identity.merchant.dto.MerchantUserResponse;
import com.stride.identity.platform.reference.ChannelAccessStatus;
import com.stride.identity.platform.reference.MerchantUserStatus;
import com.stride.identity.platform.reference.AccountStatus;
import com.stride.identity.merchant.dto.MerchantUserUpdateRequest;
import com.stride.identity.merchant.mapper.MerchantUserMapper;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditCreations;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.account.AccountDirectory;
import com.stride.identity.platform.account.UserChannelAccess;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import com.stride.identity.platform.account.UserChannelAccessRequest;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.person.PersonMapper;
import com.stride.identity.platform.person.PersonService;
import com.stride.identity.shared.exception.ForbiddenException;
import java.util.ArrayList;
import java.util.Map;
import com.stride.identity.platform.account.AccountLockoutReader;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MerchantUserServiceTest {
    @Mock
    MerchantLookup merchantLookup;
    @Mock
    PersonRepository personRepository;
    @Mock
    UserAccountRepository userAccountRepository;
    @Mock
    OrganisationUserRepository organisationUserRepository;
    @Mock
    OrganisationPersonRepository organisationPersonRepository;
    @Mock
    RoleRepository roleRepository;
    @Mock
    RoleAssignmentRepository roleAssignmentRepository;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    MerchantUserCredentialsNotifier credentialsNotifier;
    @Mock
    AuditWriter auditWriter;
    @Mock
    AccountSessionControl accountSessions;
    @Mock
    AccountLockoutReader signInLockout;
    @Mock
    AuditCreations auditCreations;
    @Mock
    AccountDirectory accountDirectory;
    @Mock
    UserChannelAccessRepository userChannelAccessRepository;

    MerchantUserService service;
    final AccessSession actor = new AccessSession(PrincipalType.USER, 1L, "family");

    @BeforeEach
    void setup() {
        service = new MerchantUserService(merchantLookup, personRepository, new PersonService(personRepository, new PersonMapper()),
                userAccountRepository, organisationUserRepository, organisationPersonRepository, roleRepository, roleAssignmentRepository, passwordEncoder, credentialsNotifier,
                auditWriter, Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC), accountSessions,
                new MerchantUserMapper(), signInLockout, auditCreations, accountDirectory, userChannelAccessRepository);
        // Responses load a page's accounts, people and roles in batch; answer those from the per-row stubs each test sets.
        lenient().when(userAccountRepository.findAllById(any())).thenAnswer(call -> {
            List<UserAccount> found = new ArrayList<>();
            for (Long id : call.<Iterable<Long>>getArgument(0))
                userAccountRepository.findById(id).ifPresent(found::add);
            return found;
        });
        lenient().when(personRepository.findAllById(any())).thenAnswer(call -> {
            List<Person> found = new ArrayList<>();
            for (Long id : call.<Iterable<Long>>getArgument(0))
                personRepository.findByIdAndDeletedFalse(id).ifPresent(found::add);
            return found;
        });
        lenient().when(roleAssignmentRepository.findActiveByUserAccountIdInAndOrganisationId(any(), anyLong()))
                .thenAnswer(call -> {
                    List<RoleAssignment> found = new ArrayList<>();
                    for (Long id : call.<Iterable<Long>>getArgument(0)) {
                        roleAssignmentRepository.findActiveByUserAccountIdAndOrganisationId(id, call.getArgument(1))
                                .forEach(assignment -> {
                                    assignment.setUserAccountId(id);
                                    found.add(assignment);
                                });
                    }
                    return found;
                });
    }

    @Test
    void createActivatesTheNewAccountImmediatelyWithAGeneratedPasswordAndNotifiesByEmail() {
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
            account.setStatus(AccountStatus.ACTIVE);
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
        var request = MerchantUserCreateRequest.builder().firstName("Ann").lastName("Otieno").email("ann@example.com").jobTitle("Finance Lead").roles(List.of("MERCHANT_VIEWER"))
                .build();

        service.create(12L, request, actor);

        ArgumentCaptor<UserAccount> savedAccount = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).saveAndFlush(savedAccount.capture());
        assertThat(savedAccount.getValue().getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(savedAccount.getValue().isPasswordChangeRequired()).isTrue();
        assertThat(savedAccount.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");

        ArgumentCaptor<String> rawPassword = ArgumentCaptor.forClass(String.class);
        verify(passwordEncoder).encode(rawPassword.capture());
        assertThat(rawPassword.getValue()).hasSizeGreaterThanOrEqualTo(12);

        verify(credentialsNotifier).sendCredentials(eq(99L), eq("ann@example.com"), eq(rawPassword.getValue()), eq("ann@example.com"), isNull());
    }

    @Test
    void createNotifiesBySmsWhenThePersonHasAPhoneNumber() {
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
            account.setStatus(AccountStatus.ACTIVE);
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
        var request = MerchantUserCreateRequest.builder().firstName("Ann").lastName("Otieno").email("ann@example.com").phoneNumber("254700000000").jobTitle("Finance Lead")
                .roles(List.of("MERCHANT_VIEWER")).build();

        service.create(12L, request, actor);

        verify(credentialsNotifier).sendCredentials(eq(99L), eq("ann@example.com"), anyString(), eq("ann@example.com"), eq("254700000000"));
    }

    @Test
    void createReusingAnExistingAccountNeitherGeneratesAPasswordNorNotifies() {
        when(roleRepository.findByCodeInAndDeletedFalse(List.of("MERCHANT_VIEWER"))).thenReturn(List.of(mock(Role.class)));
        Person existing = new Person();
        existing.setId(7L);
        existing.setEmail("ann@example.com");
        when(personRepository.findFirstByEmailAndDeletedFalse("ann@example.com")).thenReturn(Optional.of(existing));
        UserAccount existingAccount = new UserAccount();
        existingAccount.setId(99L);
        existingAccount.setStatus(AccountStatus.ACTIVE);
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
        var request = MerchantUserCreateRequest.builder().firstName("Ann").lastName("Otieno").email("ann@example.com").jobTitle("Finance Lead").roles(List.of("MERCHANT_VIEWER"))
                .build();

        service.create(12L, request, actor);

        verify(userAccountRepository, never()).saveAndFlush(any());
        verifyNoInteractions(passwordEncoder, credentialsNotifier);
    }

    @Test
    void resendCredentialsRegeneratesThePasswordEndsSessionsAndNotifiesAgain() {
        OrganisationUser link = new OrganisationUser();
        link.setId(5L);
        link.setOrganisationId(12L);
        link.setUserAccountId(99L);
        link.setStatus(MerchantUserStatus.ACTIVE);
        when(organisationUserRepository.findByIdAndOrganisationIdAndDeletedFalse(5L, 12L)).thenReturn(Optional.of(link));
        UserAccount account = new UserAccount();
        account.setId(99L);
        account.setUsername("ann@example.com");
        account.setPersonId(7L);
        account.setStatus(AccountStatus.ACTIVE);
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account));
        Person person = new Person();
        person.setId(7L);
        person.setEmail("ann@example.com");
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(person));
        when(passwordEncoder.encode(anyString())).thenReturn("new-hash");
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L))
                .thenReturn(List.of());
        when(roleAssignmentRepository.findActiveByUserAccountIdAndOrganisationId(99L, 12L))
                .thenReturn(List.of());

        service.resendCredentials(12L, 5L, actor, false);

        assertThat(account.getPasswordHash()).isEqualTo("new-hash");
        assertThat(account.isPasswordChangeRequired()).isTrue();
        verify(accountSessions).endAllSessions(99L);
        verify(credentialsNotifier).sendCredentials(eq(99L), eq("ann@example.com"), anyString(), eq("ann@example.com"), any());
    }

    @Test
    void resendCredentialsRefusesASuspendedMerchantUser() {
        OrganisationUser link = new OrganisationUser();
        link.setId(5L);
        link.setOrganisationId(12L);
        link.setStatus(MerchantUserStatus.SUSPENDED);
        when(organisationUserRepository.findByIdAndOrganisationIdAndDeletedFalse(5L, 12L)).thenReturn(Optional.of(link));

        assertThatThrownBy(() -> service.resendCredentials(12L, 5L, actor, false))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(passwordEncoder, credentialsNotifier, accountSessions);
    }

    @Test
    void refusesAStaleMerchantUserEdit() {
        OrganisationUser link = new OrganisationUser();
        link.setId(5L);
        link.setUpdatedAt(Instant.parse("2026-12-10T08:00:00Z"));
        when(organisationUserRepository.findByIdAndOrganisationIdAndDeletedFalse(5L, 12L))
                .thenReturn(Optional.of(link));

        assertThatThrownBy(() -> service.update(12L, 5L, new MerchantUserUpdateRequest(List.of("MERCHANT_ADMIN"), null, Instant.parse("2026-12-10T07:00:00Z")), actor))
                .isInstanceOf(ConflictException.class);
        verifyNoInteractions(roleAssignmentRepository, accountSessions);
    }

    @Test
    void listReportsTheRealSignInLockout() {
        OrganisationUser link = new OrganisationUser();
        link.setId(5L);
        link.setUserAccountId(99L);
        link.setStatus(MerchantUserStatus.ACTIVE);
        pageOf(link);
        UserAccount account = new UserAccount();
        account.setId(99L);
        account.setUsername("ann@example.com");
        account.setPersonId(7L);
        account.setStatus(AccountStatus.ACTIVE);
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account));
        Person person = new Person();
        person.setId(7L);
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(person));
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L))
                .thenReturn(List.of());
        when(signInLockout.isLocked(99L)).thenReturn(true);

        assertThat(service.list(12L).getItems().getFirst().isLocked()).isTrue();
    }

    private OrganisationUser listedUser(long linkId, long accountId, long personId, String status, String first, String roleCode, String permissionCode) {
        OrganisationUser link = new OrganisationUser();
        link.setId(linkId);
        link.setUserAccountId(accountId);
        link.setStatus(MerchantUserStatus.valueOf(status));
        UserAccount account = new UserAccount();
        account.setId(accountId);
        account.setPersonId(personId);
        account.setUsername(first.toLowerCase() + "@example.com");
        account.setStatus(AccountStatus.ACTIVE);
        when(userAccountRepository.findById(accountId)).thenReturn(Optional.of(account));
        Person person = new Person();
        person.setId(personId);
        person.setFirstName(first);
        person.setLastName("Tester");
        when(personRepository.findByIdAndDeletedFalse(personId)).thenReturn(Optional.of(person));
        Role role = mock(Role.class);
        org.mockito.Mockito.lenient().when(role.getCode()).thenReturn(roleCode);
        org.mockito.Mockito.lenient().when(role.permissionCodes()).thenReturn(java.util.Set.of(permissionCode));
        com.stride.identity.platform.accesscontrol.RoleAssignment assignment = new com.stride.identity.platform.accesscontrol.RoleAssignment();
        assignment.setRole(role);
        when(roleAssignmentRepository.findActiveByUserAccountIdAndOrganisationId(accountId, 12L))
                .thenReturn(List.of(assignment));
        return link;
    }

    private void pageOf(OrganisationUser... links) {
        when(organisationUserRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(links), org.springframework.data.domain.PageRequest.of(0, 25), links.length));
    }

    private static com.stride.identity.shared.dto.StatusCount statusCount(String status, long total) {
        return new com.stride.identity.shared.dto.StatusCount() {
            public Enum<?> getStatus() { return MerchantUserStatus.valueOf(status); }
            public long getTotal() { return total; }
        };
    }

    @Test
    void listShowsUsernameAndPermissionsAndTotalsEveryStatusFromOneQuery() {
        OrganisationUser ann = listedUser(5L, 99L, 7L, "ACTIVE", "Ann", "MERCHANT_ADMIN", "merchant.user.manage");
        pageOf(ann);
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());
        when(organisationUserRepository.countByStatus(12L))
                .thenReturn(List.of(statusCount("ACTIVE", 3), statusCount("SUSPENDED", 1)));

        var result = service.list(12L, com.stride.identity.merchant.dto.MerchantUserListFilter.builder().status("ACTIVE").build());

        assertThat(result.getItems()).singleElement().satisfies(user -> {
            assertThat(user.getUsername()).isEqualTo("ann@example.com");
            assertThat(user.getPermissions()).containsExactly("merchant.user.manage");
        });
        assertThat(result.getTotalItems()).isEqualTo(1);
        assertThat(result.getTotals()).containsEntry("ACTIVE", 3L).containsEntry("SUSPENDED", 1L);
    }

    @Test
    void listLoadsCreatorsAndOwnersOnceForTheWholePage() {
        OrganisationUser ann = listedUser(5L, 99L, 7L, "ACTIVE", "Ann", "MERCHANT_ADMIN", "merchant.user.manage");
        OrganisationUser ben = listedUser(6L, 100L, 8L, "ACTIVE", "Ben", "MERCHANT_VIEWER", "merchant.view");
        pageOf(ann, ben);
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());

        service.list(12L);

        verify(auditCreations).firstByEntity(AuditEntityType.ORGANISATION_USER, List.of(5L, 6L), AuditAction.MERCHANT_USER_CREATED);
        verify(organisationPersonRepository).findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L);
        verify(roleAssignmentRepository).findActiveByUserAccountIdInAndOrganisationId(List.of(99L, 100L), 12L);
    }

    @Test
    void listedUsersCarryTheirPortalAccessStatus() {
        OrganisationUser ann = listedUser(5L, 99L, 7L, "ACTIVE", "Ann", "MERCHANT_ADMIN", "merchant.user.manage");
        OrganisationUser ben = listedUser(6L, 100L, 8L, "ACTIVE", "Ben", "MERCHANT_VIEWER", "merchant.view");
        pageOf(ann, ben);
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());
        UserChannelAccess portalAccess = new UserChannelAccess();
        portalAccess.setUserAccountId(99L);
        portalAccess.setChannel("MERCHANT_PORTAL");
        portalAccess.setStatus(ChannelAccessStatus.BLOCKED);
        portalAccess.setStatusDescription("pending review");
        when(userChannelAccessRepository.findByUserAccountIdIn(List.of(99L, 100L))).thenReturn(List.of(portalAccess));

        List<MerchantUserResponse> items = service.list(12L).getItems();

        MerchantUserResponse annResponse = items.stream().filter(user -> user.getUserAccountId().equals(99L)).findFirst().orElseThrow();
        MerchantUserResponse benResponse = items.stream().filter(user -> user.getUserAccountId().equals(100L)).findFirst().orElseThrow();
        assertThat(annResponse.getPortalAccessStatus()).isEqualTo("BLOCKED");
        assertThat(annResponse.getPortalAccessStatusDescription()).isEqualTo("pending review");
        assertThat(benResponse.getPortalAccessStatus()).isNull();
        assertThat(benResponse.getPortalAccessStatusDescription()).isNull();
    }

    @Test
    void aMerchantAdminCannotResetTheSignInOfAnAccountSharedWithAnotherMerchant() {
        OrganisationUser link = activeLink();
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account(99L)));
        when(organisationUserRepository.countByUserAccountIdAndDeletedFalse(99L)).thenReturn(2L);

        assertThatThrownBy(() -> service.resendCredentials(12L, link.getId(), actor, false))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.unlock(12L, link.getId(), actor, false))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.requirePasswordChange(12L, link.getId(), actor, false))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(passwordEncoder, credentialsNotifier, accountSessions, auditWriter);
    }

    @Test
    void platformStaffCanUnlockAnAccountSharedWithAnotherMerchant() {
        OrganisationUser link = activeLink();
        UserAccount account = account(99L);
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account));
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(person(7L)));
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());

        service.unlock(12L, link.getId(), actor, true);

        verify(accountSessions).clearSignInLockout(99L);
        verify(organisationUserRepository, never()).countByUserAccountIdAndDeletedFalse(anyLong());
    }

    @Test
    void aJobTitleOnlyEditIsAuditedAsAnUpdateAndKeepsSessions() {
        OrganisationUser link = activeLink();
        link.setJobTitle("Clerk");
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account(99L)));
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(person(7L)));
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());

        service.update(12L, 5L, new MerchantUserUpdateRequest(null, " Finance Lead ", link.getUpdatedAt()), actor);

        AuditEntry entry = recordedAudit();
        assertThat(entry.getAction()).isEqualTo(AuditAction.MERCHANT_USER_UPDATED);
        assertThat(entry.getOldValues()).isEqualTo(Map.of("job_title", "Clerk"));
        assertThat(entry.getNewValues()).isEqualTo(Map.of("job_title", "Finance Lead", "user_account_id", 99L));
        verifyNoInteractions(accountSessions);
    }

    @Test
    void aRoleChangeAuditsTheRolesBeforeAndAfter() {
        OrganisationUser link = activeLink();
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account(99L)));
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(person(7L)));
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());
        Role admin = mock(Role.class);
        when(admin.getCode()).thenReturn("MERCHANT_ADMIN");
        when(roleRepository.findByCodeInAndDeletedFalse(List.of("MERCHANT_ADMIN"))).thenReturn(List.of(admin));
        Role viewer = mock(Role.class);
        when(viewer.getCode()).thenReturn("MERCHANT_VIEWER");
        RoleAssignment current = new RoleAssignment();
        current.setRole(viewer);
        when(roleAssignmentRepository.findActiveByUserAccountIdAndOrganisationId(99L, 12L))
                .thenReturn(List.of(current));

        service.update(12L, 5L, new MerchantUserUpdateRequest(List.of("MERCHANT_ADMIN"), null, link.getUpdatedAt()), actor);

        AuditEntry entry = recordedAudit();
        assertThat(entry.getAction()).isEqualTo(AuditAction.MERCHANT_USER_ROLES_CHANGED);
        assertThat(entry.getOldValues()).isEqualTo(Map.of("roles", List.of("MERCHANT_VIEWER")));
        assertThat(entry.getNewValues()).isEqualTo(Map.of("roles", List.of("MERCHANT_ADMIN"), "user_account_id", 99L));
        verify(accountSessions).endAllSessions(99L);
    }

    @Test
    void grantsPortalAccessAndEndsTheAccountsSessions() {
        OrganisationUser link = activeLink();
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account(99L)));
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(person(7L)));
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());
        when(userChannelAccessRepository.findByUserAccountIdAndChannel(99L, "MERCHANT_PORTAL")).thenReturn(Optional.empty());
        var request = UserChannelAccessRequest.builder().channel("MERCHANT_PORTAL").status("ACTIVE").reason("go-live").build();

        service.setPortalAccess(12L, link.getId(), request, actor, true);

        ArgumentCaptor<UserChannelAccess> saved = ArgumentCaptor.forClass(UserChannelAccess.class);
        verify(userChannelAccessRepository).save(saved.capture());
        assertThat(saved.getValue().getChannel()).isEqualTo("MERCHANT_PORTAL");
        assertThat(saved.getValue().getStatus().name()).isEqualTo("ACTIVE");
        verify(accountSessions).endAllSessions(99L);
        AuditEntry entry = recordedAudit();
        assertThat(entry.getAction()).isEqualTo(AuditAction.MERCHANT_USER_PORTAL_ACCESS_CHANGED);
    }

    @Test
    void blocksPortalAccessAndEndsTheAccountsSessions() {
        OrganisationUser link = activeLink();
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account(99L)));
        when(personRepository.findByIdAndDeletedFalse(7L)).thenReturn(Optional.of(person(7L)));
        when(organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());
        when(userChannelAccessRepository.findByUserAccountIdAndChannel(99L, "MERCHANT_PORTAL")).thenReturn(Optional.empty());
        var request = UserChannelAccessRequest.builder().channel("MERCHANT_PORTAL").status("BLOCKED").reason("lost-device").build();

        service.setPortalAccess(12L, link.getId(), request, actor, true);

        ArgumentCaptor<UserChannelAccess> saved = ArgumentCaptor.forClass(UserChannelAccess.class);
        verify(userChannelAccessRepository).save(saved.capture());
        assertThat(saved.getValue().getChannel()).isEqualTo("MERCHANT_PORTAL");
        assertThat(saved.getValue().getStatus().name()).isEqualTo("BLOCKED");
        // A block must end a live session at once: this is the property the endpoint exists for.
        verify(accountSessions).endAllSessions(99L);
        AuditEntry entry = recordedAudit();
        assertThat(entry.getAction()).isEqualTo(AuditAction.MERCHANT_USER_PORTAL_ACCESS_CHANGED);
    }

    @Test
    void refusesAnInvalidPortalAccessStatus() {
        OrganisationUser link = activeLink();
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account(99L)));
        var request = UserChannelAccessRequest.builder().channel("MERCHANT_PORTAL").status("SUSPENDED").reason("bad-status").build();

        assertThatThrownBy(() -> service.setPortalAccess(12L, link.getId(), request, actor, true))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrors()).extracting("field").containsExactly("status"));
        verifyNoInteractions(userChannelAccessRepository, accountSessions, auditWriter);
    }

    @Test
    void refusesWhenTheActorTargetsTheirOwnAccount() {
        OrganisationUser link = activeLink();
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account(99L)));
        AccessSession selfActor = new AccessSession(PrincipalType.USER, 99L, "family");
        var request = UserChannelAccessRequest.builder().channel("MERCHANT_PORTAL").status("BLOCKED").reason("self-block").build();

        assertThatThrownBy(() -> service.setPortalAccess(12L, link.getId(), request, selfActor, true))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(userChannelAccessRepository, accountSessions, auditWriter);
    }

    @Test
    void refusesAMerchantAdminChangingAnAccountSharedWithAnotherMerchant() {
        OrganisationUser link = activeLink();
        when(userAccountRepository.findById(99L)).thenReturn(Optional.of(account(99L)));
        when(organisationUserRepository.countByUserAccountIdAndDeletedFalse(99L)).thenReturn(2L);
        var request = UserChannelAccessRequest.builder().channel("MERCHANT_PORTAL").status("BLOCKED").reason("shared-account").build();

        assertThatThrownBy(() -> service.setPortalAccess(12L, link.getId(), request, actor, false))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(userChannelAccessRepository, accountSessions, auditWriter);
    }

    @Test
    void refusesAnyChannelOtherThanMerchantPortal() {
        OrganisationUser link = activeLink();
        var request = UserChannelAccessRequest.builder().channel("BACK_OFFICE").status("ACTIVE").reason("wrong-channel").build();

        assertThatThrownBy(() -> service.setPortalAccess(12L, link.getId(), request, actor, true))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrors()).extracting("field").containsExactly("channel"));
        verifyNoInteractions(userChannelAccessRepository, accountSessions, auditWriter);
    }

    private OrganisationUser activeLink() {
        OrganisationUser link = new OrganisationUser();
        link.setId(5L);
        link.setOrganisationId(12L);
        link.setUserAccountId(99L);
        link.setStatus(MerchantUserStatus.ACTIVE);
        link.setUpdatedAt(Instant.parse("2026-12-09T08:00:00Z"));
        when(organisationUserRepository.findByIdAndOrganisationIdAndDeletedFalse(5L, 12L)).thenReturn(Optional.of(link));
        return link;
    }

    private static UserAccount account(long id) {
        UserAccount account = new UserAccount();
        account.setId(id);
        account.setUsername("ann@example.com");
        account.setPersonId(7L);
        account.setStatus(AccountStatus.ACTIVE);
        return account;
    }

    private static Person person(long id) {
        Person person = new Person();
        person.setId(id);
        person.setFirstName("Ann");
        person.setLastName("Otieno");
        person.setEmail("ann@example.com");
        return person;
    }

    private AuditEntry recordedAudit() {
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(auditWriter).record(entry.capture());
        return entry.getValue();
    }

    @Test
    void listShowsTheOldestUsersFirst() {
        when(organisationUserRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Pageable.class))).thenReturn(org.springframework.data.domain.Page.empty());

        service.list(12L, com.stride.identity.merchant.dto.MerchantUserListFilter.builder().build());

        ArgumentCaptor<org.springframework.data.domain.Pageable> pageable = ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        verify(organisationUserRepository).findAll(any(org.springframework.data.jpa.domain.Specification.class), pageable.capture());
        assertThat(pageable.getValue().getSort()).isEqualTo(org.springframework.data.domain.Sort.by("createdAt").ascending()
                .and(org.springframework.data.domain.Sort.by("id").descending()));
    }
}
