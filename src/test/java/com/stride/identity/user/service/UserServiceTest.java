package com.stride.identity.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import com.stride.identity.platform.reference.ChannelAccessStatus;
import com.stride.identity.platform.reference.AccountStatus;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleCatalogueResponse;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.account.AccountDirectory;
import com.stride.identity.platform.account.AccountLockoutReader;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.account.UserChannelAccess;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditCreations;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonMapper;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.person.PersonService;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import com.stride.identity.shared.dto.StatusCount;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.account.UserChannelAccessRequest;
import com.stride.identity.user.dto.UserCreateRequest;
import com.stride.identity.user.dto.UserCredentialsResetRequest;
import com.stride.identity.user.dto.UserListFilter;
import com.stride.identity.user.dto.UserResponse;
import com.stride.identity.user.dto.UserStatusRequest;
import com.stride.identity.user.dto.UserUpdateRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserServiceTest {
    private static final Instant LOADED = Instant.parse("2026-12-12T08:00:00Z");
    private final AccessSession admin = new AccessSession(PrincipalType.USER, 1L, "family");

    private UserAccountRepository accounts;
    private PersonRepository people;
    private RoleRepository roles;
    private RoleAssignmentRepository assignments;
    private CommunicationOutboxWriter communication;
    private PasswordEncoder passwords;
    private UserChannelAccessRepository channels;
    private AccountSessionControl sessions;
    private AuditWriter audit;
    private AccountLockoutReader lockout;
    private AuditCreations creations;
    private AccountDirectory directory;
    private UserService users;

    @BeforeEach
    void setUp() {
        accounts = mock(UserAccountRepository.class);
        people = mock(PersonRepository.class);
        roles = mock(RoleRepository.class);
        assignments = mock(RoleAssignmentRepository.class);
        communication = mock(CommunicationOutboxWriter.class);
        passwords = mock(PasswordEncoder.class);
        channels = mock(UserChannelAccessRepository.class);
        sessions = mock(AccountSessionControl.class);
        audit = mock(AuditWriter.class);
        lockout = mock(AccountLockoutReader.class);
        creations = mock(AuditCreations.class);
        directory = mock(AccountDirectory.class);
        users = new UserService(accounts, people, new PersonService(people, new PersonMapper()), roles, assignments, channels, sessions, communication, passwords, audit,
                Clock.systemUTC(), new UserResponseAssembler(people, assignments, channels, lockout, creations, directory));
    }

    @Test
    void createStoresAnActiveAccountAndEmailsItsTemporaryPassword() {
        when(accounts.findByUsername("ann.admin")).thenReturn(Optional.empty());
        when(people.findFirstByPhoneNumberAndDeletedFalse("254700000000")).thenReturn(Optional.empty());
        when(people.findFirstByEmailAndDeletedFalse("ann@example.com")).thenReturn(Optional.empty());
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
        when(people.findAllById(List.of(5L))).thenReturn(List.of(person(5L, "Ann")));

        UserResponse result = users.create(UserCreateRequest.builder().firstName("Ann").middleName(" Wanjiru ").lastName("Admin")
                .username("Ann.Admin").email("Ann@Example.com").phoneNumber("254700000000").build(), admin);

        assertThat(result.getStatus()).isEqualTo("ACTIVE");
        assertThat(result.getUsername()).isEqualTo("ann.admin");
        verify(communication).requestEmail(startsWith("staff-credentials:8"), eq("ann@example.com"), contains("initial password"));
        ArgumentCaptor<Person> saved = ArgumentCaptor.forClass(Person.class);
        verify(people).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getMiddleName()).isEqualTo("Wanjiru");
        assertThat(auditOf(AuditAction.STAFF_CREATED).getNewValues()).isEqualTo(Map.of("username", "ann.admin", "status", "ACTIVE"));
    }

    @Test
    void createRefusesAPhoneNumberThatBelongsToAnotherPerson() {
        when(accounts.findByUsername("ann.admin")).thenReturn(Optional.empty());
        when(people.findFirstByEmailAndDeletedFalse("ann@example.com")).thenReturn(Optional.empty());
        when(people.findFirstByPhoneNumberAndDeletedFalse("254700000000")).thenReturn(Optional.of(person(99L, "Other")));

        assertThatThrownBy(() -> users.create(UserCreateRequest.builder().firstName("Ann").lastName("Admin")
                .username("ann.admin").email("ann@example.com").phoneNumber("254700000000").build(), admin))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Phone number belongs to another person");
        verify(accounts, never()).saveAndFlush(any());
    }

    @Test
    void usersCannotSuspendTheirOwnAccount() {
        UserAccount account = account(1L, 5L, "me", false);
        when(accounts.findById(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> users.changeStatus(1L, UserStatusRequest.builder().status("SUSPENDED").reason("Security review").updatedAt(account.getUpdatedAt()).build(), admin))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void updateRefusesAnEmailThatBelongsToAnotherPerson() {
        UserAccount account = account(8L, 5L, "ann", false);
        when(accounts.findById(8L)).thenReturn(Optional.of(account));
        when(people.findByIdAndDeletedFalse(5L)).thenReturn(Optional.of(person(5L, "Ann")));
        when(people.findFirstByEmailAndDeletedFalse("ben@example.com")).thenReturn(Optional.of(person(6L, "Ben")));

        assertThatThrownBy(() -> users.update(8L, UserUpdateRequest.builder().email("Ben@Example.com")
                .updatedAt(account.getUpdatedAt()).build(), admin))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Email belongs to another person");
        verify(people, never()).save(any());
        verifyNoInteractions(audit);
    }

    @Test
    void statusChangeAuditsThePreviousAndNewStatusWithTheReason() {
        UserAccount account = account(8L, 5L, "ann", false);
        when(accounts.findById(8L)).thenReturn(Optional.of(account));
        when(people.findAllById(List.of(5L))).thenReturn(List.of(person(5L, "Ann")));

        users.changeStatus(8L, UserStatusRequest.builder().status("SUSPENDED").reason("Left the company")
                .updatedAt(LOADED).build(), admin);

        AuditEntry entry = auditOf(AuditAction.STAFF_STATUS_CHANGED);
        assertThat(entry.getOldValues()).isEqualTo(Map.of("status", "ACTIVE"));
        assertThat(entry.getNewValues()).isEqualTo(Map.of("status", "SUSPENDED", "reason", "Left the company"));
        assertThat(entry.getUserAccountId()).isEqualTo(1L);
        assertThat(account.getUpdatedAt()).isAfter(LOADED);
    }

    @Test
    void roleAssignmentAuditsTheRoleCode() {
        UserAccount account = account(8L, 5L, "ann", false);
        when(accounts.findById(8L)).thenReturn(Optional.of(account));
        Role role = mock(Role.class);
        when(role.getCode()).thenReturn("KYB_REVIEWER");
        when(roles.findByCodeAndDeletedFalse("KYB_REVIEWER")).thenReturn(Optional.of(role));
        when(people.findAllById(List.of(5L))).thenReturn(List.of(person(5L, "Ann")));

        users.assignRole(8L, "KYB_REVIEWER", admin);

        assertThat(auditOf(AuditAction.STAFF_ROLE_ASSIGNED).getNewValues()).isEqualTo(Map.of("roleCode", "KYB_REVIEWER"));
    }

    @Test
    void removeRoleDeletesTheAssignmentEndsSessionsAndAuditsTheRoleCode() {
        UserAccount account = loadedAccount();
        RoleAssignment assignment = assignment("KYB_REVIEWER", null);
        when(assignments.findActiveByUserAccountId(8L)).thenReturn(List.of(assignment));

        users.removeRole(8L, "KYB_REVIEWER", admin);

        assertThat(assignment.isDeleted()).isTrue();
        assertThat(account.getUpdatedAt()).isAfter(LOADED);
        verify(sessions).endAllSessions(8L);
        assertThat(auditOf(AuditAction.STAFF_ROLE_REMOVED).getNewValues()).isEqualTo(Map.of("roleCode", "KYB_REVIEWER"));
    }

    @Test
    void removeRoleLeavesARoleHeldOnAMerchantAlone() {
        loadedAccount();
        RoleAssignment merchantRole = assignment("KYB_REVIEWER", 12L);
        when(assignments.findActiveByUserAccountId(8L)).thenReturn(List.of(merchantRole));

        assertThatThrownBy(() -> users.removeRole(8L, "KYB_REVIEWER", admin)).isInstanceOf(NotFoundException.class);
        assertThat(merchantRole.isDeleted()).isFalse();
        verifyNoInteractions(sessions, audit);
    }

    @Test
    void blockingTheChannelSavesItEndsSessionsAndAuditsTheReason() {
        loadedAccount();
        when(channels.findByUserAccountIdAndChannel(8L, "BACK_OFFICE")).thenReturn(Optional.empty());

        users.setChannelAccess(8L, channelRequest("BACK_OFFICE", "BLOCKED"), admin);

        ArgumentCaptor<UserChannelAccess> saved = ArgumentCaptor.forClass(UserChannelAccess.class);
        verify(channels).save(saved.capture());
        assertThat(saved.getValue().getUserAccountId()).isEqualTo(8L);
        assertThat(saved.getValue().getChannel()).isEqualTo("BACK_OFFICE");
        assertThat(saved.getValue().getStatus()).isEqualTo(ChannelAccessStatus.BLOCKED);
        assertThat(saved.getValue().getStatusDescription()).isEqualTo("Security review");
        verify(sessions).endAllSessions(8L);
        assertThat(auditOf(AuditAction.STAFF_CHANNEL_CHANGED).getNewValues())
                .isEqualTo(Map.of("channel", "BACK_OFFICE", "status", "BLOCKED", "reason", "Security review"));
    }

    @ParameterizedTest
    @CsvSource({"MERCHANT_PORTAL, BLOCKED", "BACK_OFFICE, SUSPENDED"})
    void channelAccessRefusesAnotherChannelOrStatus(String channel, String status) {
        loadedAccount();

        assertThatThrownBy(() -> users.setChannelAccess(8L, channelRequest(channel, status), admin))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(channels, sessions, audit);
    }

    @Test
    void resetCredentialsEmailsATemporaryPasswordAndEndsSessionsWithoutAuditingIt() {
        UserAccount account = loadedAccount();
        when(people.findByIdAndDeletedFalse(5L)).thenReturn(Optional.of(person(5L, "Ann")));
        when(passwords.encode(anyString())).thenReturn("new-hash");

        users.resetCredentials(8L, resetRequest(LOADED), admin);

        ArgumentCaptor<String> password = ArgumentCaptor.forClass(String.class);
        verify(passwords).encode(password.capture());
        assertThat(account.getPasswordHash()).isEqualTo("new-hash");
        assertThat(account.isPasswordChangeRequired()).isTrue();
        verify(sessions).endAllSessions(8L);
        verify(communication).requestEmail(startsWith("staff-credentials-reset:8:"), eq("ann@example.com"), contains(password.getValue()));
        assertThat(auditOf(AuditAction.STAFF_CREDENTIALS_RESET).getNewValues())
                .isEqualTo(Map.of("reason", "Security review", "passwordChangeRequired", true));
    }

    @Test
    void resetCredentialsRefusesASuspendedAccount() {
        loadedAccount().setStatus(AccountStatus.SUSPENDED);

        assertThatThrownBy(() -> users.resetCredentials(8L, resetRequest(LOADED), admin)).isInstanceOf(ValidationException.class);
        verifyNoInteractions(passwords, communication, sessions, audit);
    }

    @Test
    void resetCredentialsRefusesAnOutdatedUpdatedAt() {
        loadedAccount();

        assertThatThrownBy(() -> users.resetCredentials(8L, resetRequest(LOADED.minusSeconds(60)), admin))
                .hasMessageContaining("changed since you loaded it");
        verifyNoInteractions(passwords, communication, sessions, audit);
    }

    @Test
    void usersCannotChangeTheirOwnRolesChannelOrCredentials() {
        when(accounts.findById(1L)).thenReturn(Optional.of(account(1L, 5L, "me", false)));

        assertThatThrownBy(() -> users.removeRole(1L, "KYB_REVIEWER", admin)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> users.setChannelAccess(1L, channelRequest("BACK_OFFICE", "ACTIVE"), admin))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> users.resetCredentials(1L, resetRequest(LOADED), admin)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(passwords, communication, channels, sessions, audit);
    }

    @Test
    void listShowsLockoutPasswordStateCreatorAndPermissionsForOnePageInBatchQueries() {
        UserAccount locked = account(8L, 5L, "ann.locked", true);
        UserAccount open = account(9L, 6L, "ben.open", false);
        when(accounts.findAll(org.mockito.ArgumentMatchers.<Specification<UserAccount>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(locked, open), PageRequest.of(0, 25), 2));
        when(accounts.countByStatus("STAFF")).thenReturn(List.of(new StatusCount() {
            public Enum<?> getStatus() { return AccountStatus.ACTIVE; }
            public long getTotal() { return 2; }
        }));
        when(people.findAllById(List.of(5L, 6L))).thenReturn(List.of(person(5L, "Ann"), person(6L, "Ben")));
        when(lockout.isLocked(8L)).thenReturn(true);
        Role role = mock(Role.class);
        when(role.getCode()).thenReturn("STAFF_ADMIN");
        when(role.permissionCodes()).thenReturn(Set.of("backoffice.audit.view"));
        RoleAssignment assignment = new RoleAssignment();
        assignment.setUserAccountId(8L);
        assignment.setRole(role);
        when(assignments.findActiveGlobalByUserAccountIdIn(List.of(8L, 9L)))
                .thenReturn(List.of(assignment));
        AuditLog created = new AuditLog();
        created.setUserAccountId(1L);
        created.setEntityId(8L);
        created.setCreatedAt(Instant.parse("2026-12-01T08:00:00Z"));
        when(creations.firstByEntity("user_account", List.of(8L, 9L), AuditAction.STAFF_CREATED)).thenReturn(Map.of(8L, created));
        when(directory.fullNames(List.of(1L))).thenReturn(Map.of(1L, "Root Admin"));

        var page = users.list(UserListFilter.builder().build());

        assertThat(page.items()).hasSize(2).first().satisfies(row -> {
            assertThat(row.getUsername()).isEqualTo("ann.locked");
            assertThat(row.isLocked()).isTrue();
            assertThat(row.isPasswordChangeRequired()).isTrue();
            assertThat(row.getPermissions()).containsExactly("backoffice.audit.view");
            assertThat(row.getPhoneNumberMasked()).isEqualTo("254700***005");
            assertThat(row.getCreatedBy()).isEqualTo(UserResponse.Actor.builder().id(1L).name("Root Admin")
                    .at(Instant.parse("2026-12-01T08:00:00Z")).build());
        });
        assertThat(page.items().get(1).isLocked()).isFalse();
        assertThat(page.items().get(1).getRoles()).isEmpty();
        assertThat(page.totals()).containsEntry("ACTIVE", 2L);
        verify(people, never()).findByIdAndDeletedFalse(any());
    }

    @Test
    void listShowsTheLatestUpdatedUsersFirst() {
        when(accounts.findAll(org.mockito.ArgumentMatchers.<Specification<UserAccount>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        users.list(UserListFilter.builder().build());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(accounts).findAll(org.mockito.ArgumentMatchers.<Specification<UserAccount>>any(), pageable.capture());
        assertThat(pageable.getValue().getSort())
                .isEqualTo(Sort.by("updatedAt").descending().and(Sort.by(Sort.Direction.DESC, "id")));
    }

    /** Account 8, held by person 5 and ready for one change and its response. */
    private UserAccount loadedAccount() {
        UserAccount account = account(8L, 5L, "ann", false);
        when(accounts.findById(8L)).thenReturn(Optional.of(account));
        when(people.findAllById(List.of(5L))).thenReturn(List.of(person(5L, "Ann")));
        return account;
    }

    @Test
    void roleOptionsMarksLegacyAndSuperAdminRolesLockedAndEchoesUpdatedAt() {
        Instant updated = Instant.parse("2026-12-20T09:30:00Z");
        Role superAdmin = roleWithCode("BACKOFFICE_SUPER_ADMIN", updated);
        Role legacy = roleWithCode("STAFF_ADMIN", updated);
        Role pspAdmin = roleWithCode("BACKOFFICE_ADMIN", updated);
        Role newlyCreated = roleWithCode("BACKOFFICE_SUPPORT_AGENT", updated);
        when(roles.findByDeletedFalse()).thenReturn(List.of(superAdmin, legacy, pspAdmin, newlyCreated));

        Map<String, RoleCatalogueResponse> byCode = users.roleOptions().stream()
                .collect(Collectors.toMap(RoleCatalogueResponse::getCode, response -> response));

        assertThat(byCode.get("BACKOFFICE_SUPER_ADMIN").isLocked()).isTrue();
        assertThat(byCode.get("STAFF_ADMIN").isLocked()).isTrue();
        assertThat(byCode.get("BACKOFFICE_ADMIN").isLocked()).isFalse();
        assertThat(byCode.get("BACKOFFICE_ADMIN").getUpdatedAt()).isEqualTo(updated);
        // An unrecognised, newly-created-style code is editable, not locked: EditableRoles is a
        // denylist of legacy/marker codes, not an allowlist a new role would fail to be on.
        assertThat(byCode.get("BACKOFFICE_SUPPORT_AGENT").isLocked()).isFalse();
    }

    private static Role roleWithCode(String code, Instant updatedAt) {
        Role role = mock(Role.class);
        when(role.getCode()).thenReturn(code);
        when(role.getUpdatedAt()).thenReturn(updatedAt);
        return role;
    }

    private static RoleAssignment assignment(String roleCode, Long organisationId) {
        Role role = mock(Role.class);
        when(role.getCode()).thenReturn(roleCode);
        RoleAssignment assignment = new RoleAssignment();
        assignment.setUserAccountId(8L);
        assignment.setOrganisationId(organisationId);
        assignment.setRole(role);
        return assignment;
    }

    private static UserChannelAccessRequest channelRequest(String channel, String status) {
        return UserChannelAccessRequest.builder().channel(channel).status(status).reason("Security review").build();
    }

    private static UserCredentialsResetRequest resetRequest(Instant updatedAt) {
        return UserCredentialsResetRequest.builder().reason("Security review").updatedAt(updatedAt).build();
    }

    private AuditEntry auditOf(AuditAction action) {
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().getAction()).isEqualTo(action);
        return entry.getValue();
    }

    private static UserAccount account(long id, long personId, String username, boolean passwordChangeRequired) {
        UserAccount account = new UserAccount();
        account.setId(id);
        account.setPersonId(personId);
        account.setUserType("STAFF");
        account.setUsername(username);
        account.setStatus(AccountStatus.ACTIVE);
        account.setPasswordChangeRequired(passwordChangeRequired);
        account.setCreatedAt(Instant.parse("2026-12-01T08:00:00Z"));
        account.setUpdatedAt(LOADED);
        return account;
    }

    private static Person person(long id, String firstName) {
        Person person = new Person();
        person.setId(id);
        person.setFirstName(firstName);
        person.setLastName("User");
        person.setEmail(firstName.toLowerCase() + "@example.com");
        person.setPhoneNumber("25470000000" + id);
        return person;
    }
}
