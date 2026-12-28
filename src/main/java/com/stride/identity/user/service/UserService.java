package com.stride.identity.user.service;

import com.stride.identity.platform.accesscontrol.EditableRoles;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleCatalogueResponse;
import com.stride.identity.platform.reference.ChannelAccessStatus;
import com.stride.identity.platform.reference.AccountStatus;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.account.AccountCodes;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.account.UserChannelAccess;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.NewPerson;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.person.PersonService;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.dto.StatusCount;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.util.RowVersions;
import com.stride.identity.shared.util.TextNormaliser;
import com.stride.identity.shared.validation.ReasonValidator;
import com.stride.identity.platform.account.UserChannelAccessRequest;
import com.stride.identity.user.dto.UserCreateRequest;
import com.stride.identity.user.dto.UserCredentialsResetRequest;
import com.stride.identity.user.dto.UserListFilter;
import com.stride.identity.user.dto.UserResponse;
import com.stride.identity.user.dto.UserStatusRequest;
import com.stride.identity.user.dto.UserUpdateRequest;
import com.stride.identity.user.repository.UserSpecifications;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates and manages back-office users: their accounts, global roles and back-office channel
 * access. Access changes end the user's sessions and are audited in the same transaction, and an
 * administrator can't change their own access.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {
    /** Long enough to clear {@code PasswordChangeService}'s minimum with margin. */
    private static final int TEMPORARY_PASSWORD_LENGTH = 16;
    private static final String MERCHANT_ROLE_PREFIX = "MERCHANT_";
    private static final String USER_NOT_FOUND = "User not found.";
    private static final String STALE_USER = "This user changed since you loaded it. Refresh and try again.";

    private final UserAccountRepository userAccountRepository;
    private final PersonRepository personRepository;
    private final PersonService personService;
    private final RoleRepository roleRepository;
    private final RoleAssignmentRepository roleAssignmentRepository;
    private final UserChannelAccessRepository userChannelAccessRepository;
    private final AccountSessionControl sessions;
    private final CommunicationOutboxWriter communication;
    private final PasswordEncoder passwords;
    private final AuditWriter audit;
    private final Clock clock;
    private final UserResponseAssembler userResponseAssembler;

    /**
     * One page of back-office users, filtered and sorted in SQL on indexed {@code user_account}
     * columns, with people, roles, channel access and creators loaded once for the page.
     * {@code totals} count every back-office user by status, whatever the filter.
     */
    @Transactional(readOnly = true)
    public PagedResponse<UserResponse> list(UserListFilter filter) {
        filter.validate();
        Page<UserAccount> page = userAccountRepository.findAll(UserSpecifications.backOfficeUsersMatching(filter), filter.pageable(Sort.by("updatedAt").descending()));
        return PagedResponse.of(userResponseAssembler.toResponses(page.getContent()), filter.getPage(), filter.getPageSize(), page.getTotalElements(),
                StatusCount.toTotals(userAccountRepository.countByStatus(AccountCodes.BACK_OFFICE_USER_TYPE)));
    }

    @Transactional(readOnly = true)
    public UserResponse get(long id) {
        return userResponseAssembler.toResponse(requireUser(id));
    }

    @Transactional(readOnly = true)
    public List<RoleCatalogueResponse> roleOptions() {
        return roleRepository.findByDeletedFalse().stream().map(role -> RoleCatalogueResponse.builder()
                .code(role.getCode())
                .name(role.getName())
                .description(role.getDescription())
                .audience(isMerchantRole(role.getCode()) ? "MERCHANT" : "STAFF")
                .permissions(role.permissionCodes().stream().sorted().toList())
                .locked(EditableRoles.isLocked(role.getCode()))
                .updatedAt(role.getUpdatedAt())
                .build())
                .sorted(Comparator.comparing(RoleCatalogueResponse::getCode)).toList();
    }

    /** Creates an active account that must change the emailed temporary password at first sign-in. */
    @Transactional
    public UserResponse create(UserCreateRequest request, AccessSession actor) {
        String username = requireFreeUsername(request.getUsername());
        Person person = personService.findOrCreateAccountHolder(toNewPerson(request));
        requireNoBackOfficeAccount(person);
        String password = RandomTokens.password(TEMPORARY_PASSWORD_LENGTH);
        UserAccount account = userAccountRepository.saveAndFlush(newAccount(person.getId(), username, passwords.encode(password)));
        emailInitialPassword(account, person, password);
        recordAudit(AuditAction.STAFF_CREATED, account.getId(), actor, Map.of("username", username, "status", account.getStatus().name()));
        log.info("[Users][Create] account created: accountId={}, actorId={}", account.getId(), actor.principalId());
        return userResponseAssembler.toResponse(account);
    }

    /**
     * Edits the user's person details. A new email or phone that belongs to another person is
     * refused, since the person row is shared with any merchant membership they hold.
     */
    @Transactional
    public UserResponse update(long id, UserUpdateRequest request, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        RowVersions.requireCurrent(account.getUpdatedAt(), request.getUpdatedAt(), STALE_USER);
        Person person = requirePerson(account);
        List<String> changedFields = applyProfileChanges(person, request);
        person.setUpdatedAt(DbTime.now(clock));
        personRepository.save(person);
        saveWithNewUpdatedAt(account);
        recordAudit(AuditAction.STAFF_UPDATED, id, actor, Map.of("changedFields", changedFields));
        log.info("[Users][Update] profile updated: accountId={}, fields={}, actorId={}", id, changedFields, actor.principalId());
        return userResponseAssembler.toResponse(account);
    }

    @Transactional
    public UserResponse changeStatus(long id, UserStatusRequest request, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        RowVersions.requireCurrent(account.getUpdatedAt(), request.getUpdatedAt(), STALE_USER);
        if (!List.of(AccountStatus.ACTIVE.name(), AccountStatus.SUSPENDED.name()).contains(request.getStatus())) {
            throw ValidationException.field("status", "Use ACTIVE or SUSPENDED.");
        }
        String reason = ReasonValidator.requireReason("reason", request.getReason());
        String previous = account.getStatus().name();
        account.setStatus(AccountStatus.valueOf(request.getStatus()));
        account.setStatusDescription(reason);
        saveWithNewUpdatedAt(account);
        sessions.endAllSessions(id);
        recordAudit(AuditAction.STAFF_STATUS_CHANGED, id, actor, Map.of("status", previous), Map.of("status", account.getStatus().name(), "reason", reason));
        log.info("[Users][Status] status changed: accountId={}, status={}, actorId={}", id, account.getStatus(), actor.principalId());
        return userResponseAssembler.toResponse(account);
    }

    @Transactional
    public UserResponse assignRole(long id, String code, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        Role role = requireBackOfficeRole(code);
        requireRoleNotAssigned(id, code);
        roleAssignmentRepository.save(newGlobalAssignment(id, role));
        saveWithNewUpdatedAt(account);
        sessions.endAllSessions(id);
        recordAudit(AuditAction.STAFF_ROLE_ASSIGNED, id, actor, Map.of("roleCode", code));
        log.info("[Users][Roles] role assigned: accountId={}, role={}, actorId={}", id, code, actor.principalId());
        return userResponseAssembler.toResponse(account);
    }

    @Transactional
    public UserResponse removeRole(long id, String code, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        RoleAssignment assignment = globalRoles(id).stream().filter(row -> row.getRole().getCode().equals(code))
                .findFirst().orElseThrow(() -> new NotFoundException("Role assignment not found."));
        assignment.setDeleted(true);
        assignment.setUpdatedAt(DbTime.now(clock));
        saveWithNewUpdatedAt(account);
        sessions.endAllSessions(id);
        recordAudit(AuditAction.STAFF_ROLE_REMOVED, id, actor, Map.of("roleCode", code));
        log.info("[Users][Roles] role removed: accountId={}, role={}, actorId={}", id, code, actor.principalId());
        return userResponseAssembler.toResponse(account);
    }

    /**
     * Sets the user's back-office channel to {@code ACTIVE} or {@code BLOCKED}.
     * A blocked user's roles grant nothing.
     */
    @Transactional
    public UserResponse setChannelAccess(long id, UserChannelAccessRequest request, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        requireSupportedChannelChange(request);
        String reason = ReasonValidator.requireReason("reason", request.getReason());
        saveBackOfficeChannel(id, ChannelAccessStatus.valueOf(request.getStatus()), reason);
        saveWithNewUpdatedAt(account);
        sessions.endAllSessions(id);
        recordAudit(AuditAction.STAFF_CHANNEL_CHANGED, id, actor, Map.of("channel", AccountCodes.BACK_OFFICE_CHANNEL, "status", request.getStatus(), "reason", reason));
        log.info("[Users][Channel] channel access changed: accountId={}, channel={}, status={}, actorId={}",
                id, AccountCodes.BACK_OFFICE_CHANNEL, request.getStatus(), actor.principalId());
        return userResponseAssembler.toResponse(account);
    }

    /** Issues a new temporary password by email and ends the account's existing sessions. */
    @Transactional
    public UserResponse resetCredentials(long id, UserCredentialsResetRequest request, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        RowVersions.requireCurrent(account.getUpdatedAt(), request.getUpdatedAt(), STALE_USER);
        String reason = ReasonValidator.requireReason("reason", request.getReason());
        requireActive(account);
        Person person = requirePerson(account);
        String password = RandomTokens.password(TEMPORARY_PASSWORD_LENGTH);
        account.setPasswordHash(passwords.encode(password));
        account.setPasswordChangeRequired(true);
        saveWithNewUpdatedAt(account);
        sessions.endAllSessions(id);
        emailTemporaryPassword(account, person, password);
        recordAudit(AuditAction.STAFF_CREDENTIALS_RESET, id, actor, Map.of("reason", reason, "passwordChangeRequired", true));
        log.info("[Users][Credentials] credentials reset: accountId={}, actorId={}", id, actor.principalId());
        return userResponseAssembler.toResponse(account);
    }

    private String requireFreeUsername(String requested) {
        String username = TextNormaliser.lowerCaseOrNull(requested);
        if (userAccountRepository.findByUsername(username).isPresent()) {
            throw ValidationException.duplicate("username", "Username is already used.");
        }
        return username;
    }

    private void requireNoBackOfficeAccount(Person person) {
        if (userAccountRepository.findByUserTypeAndPersonId(AccountCodes.BACK_OFFICE_USER_TYPE, person.getId()).isPresent()) {
            throw ValidationException.duplicate("email", "This person already has a back-office account.");
        }
    }

    private static void requireActive(UserAccount account) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw ValidationException.field("status", "Reactivate the account before resetting its credentials.");
        }
    }

    private static void requireSupportedChannelChange(UserChannelAccessRequest request) {
        if (!AccountCodes.BACK_OFFICE_CHANNEL.equals(request.getChannel())) {
            throw ValidationException.field("channel", "Use BACK_OFFICE.");
        }
        if (!List.of(ChannelAccessStatus.ACTIVE.name(), ChannelAccessStatus.BLOCKED.name()).contains(request.getStatus())) {
            throw ValidationException.field("status", "Use ACTIVE or BLOCKED.");
        }
    }

    private void requireRoleNotAssigned(long accountId, String code) {
        if (globalRoles(accountId).stream().anyMatch(row -> row.getRole().getCode().equals(code))) {
            throw ValidationException.duplicate("roleCode", "This role is already assigned.");
        }
    }

    private static NewPerson toNewPerson(UserCreateRequest request) {
        return NewPerson.builder()
                .firstName(request.getFirstName())
                .middleName(request.getMiddleName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .phoneNumber(request.getPhoneNumber())
                .build();
    }

    /** Applies the fields that were sent and returns their names for the audit row. */
    private List<String> applyProfileChanges(Person person, UserUpdateRequest request) {
        List<String> changedFields = new ArrayList<>();
        if (request.getFirstName() != null) {
            person.setFirstName(request.getFirstName().trim());
            changedFields.add("firstName");
        }
        if (request.getMiddleName() != null) {
            person.setMiddleName(TextNormaliser.trimOrNull(request.getMiddleName()));
            changedFields.add("middleName");
        }
        if (request.getLastName() != null) {
            person.setLastName(request.getLastName().trim());
            changedFields.add("lastName");
        }
        personService.changeContact(person, request.getEmail(), request.getPhoneNumber());
        if (request.getEmail() != null) changedFields.add("email");
        if (request.getPhoneNumber() != null) changedFields.add("phoneNumber");
        return changedFields;
    }

    private void saveBackOfficeChannel(long accountId, ChannelAccessStatus status, String reason) {
        UserChannelAccess access = userChannelAccessRepository
                .findByUserAccountIdAndChannel(accountId, AccountCodes.BACK_OFFICE_CHANNEL)
                .orElseGet(UserChannelAccess::new);
        access.setUserAccountId(accountId);
        access.setChannel(AccountCodes.BACK_OFFICE_CHANNEL);
        access.setStatus(status);
        access.setStatusDescription(reason);
        access.setUpdatedAt(DbTime.now(clock));
        userChannelAccessRepository.save(access);
    }

    private static RoleAssignment newGlobalAssignment(long accountId, Role role) {
        RoleAssignment assignment = new RoleAssignment();
        assignment.setUserAccountId(accountId);
        assignment.setRole(role);
        return assignment;
    }

    private void emailInitialPassword(UserAccount account, Person person, String password) {
        communication.requestEmail("staff-credentials:" + account.getId(), person.getEmail(),
                "Your Stride username is " + account.getUsername() + " and your initial password is " + password + ". Change it when you first sign in.");
    }

    private void emailTemporaryPassword(UserAccount account, Person person, String password) {
        // updatedAt moves on every edit (RowVersions.nextUpdatedAt), so each reset gets its own reference.
        communication.requestEmail("staff-credentials-reset:" + account.getId() + ":" + account.getUpdatedAt().getEpochSecond(),
                person.getEmail(), "Your Stride username is " + account.getUsername() + " and your new temporary password is " + password + ". Change it when you sign in.");
    }

    private UserAccount newAccount(long personId, String username, String passwordHash) {
        UserAccount account = new UserAccount();
        account.setUserType(AccountCodes.BACK_OFFICE_USER_TYPE);
        account.setPersonId(personId);
        account.setUsername(username);
        account.setPasswordHash(passwordHash);
        account.setPasswordChangeRequired(true);
        account.setStatus(AccountStatus.ACTIVE);
        account.setCreatedAt(DbTime.now(clock));
        account.setUpdatedAt(account.getCreatedAt());
        return account;
    }

    private List<RoleAssignment> globalRoles(long id) {
        return roleAssignmentRepository.findActiveByUserAccountId(id).stream()
                .filter(RoleAssignment::isGlobal).toList();
    }

    private Role requireBackOfficeRole(String code) {
        if (isMerchantRole(code)) throw ValidationException.field("roleCode", "Choose a back-office role.");
        return roleRepository.findByCodeAndDeletedFalse(code)
                .orElseThrow(() -> ValidationException.field("roleCode", "Role not found."));
    }

    private static boolean isMerchantRole(String code) {
        return code != null && code.startsWith(MERCHANT_ROLE_PREFIX);
    }

    private UserAccount requireUser(long id) {
        return userAccountRepository.findById(id)
                .filter(UserAccount::isBackOffice)
                .orElseThrow(() -> new NotFoundException(USER_NOT_FOUND));
    }

    private Person requirePerson(UserAccount account) {
        return personRepository.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new NotFoundException("Person not found."));
    }

    private static void requireOtherUser(UserAccount account, AccessSession actor) {
        if (actor.isUser() && account.getId().equals(actor.principalId())) {
            throw new ForbiddenException("Ask another admin to change your access.");
        }
    }

    private void saveWithNewUpdatedAt(UserAccount account) {
        account.setUpdatedAt(RowVersions.nextUpdatedAt(account.getUpdatedAt(), clock));
        userAccountRepository.save(account);
    }

    private void recordAudit(AuditAction action, long accountId, AccessSession actor, Map<String, ?> newValues) {
        recordAudit(action, accountId, actor, null, newValues);
    }

    private void recordAudit(AuditAction action, long accountId, AccessSession actor, Map<String, ?> oldValues, Map<String, ?> newValues) {
        audit.record(AuditEntry.performedBy(actor).action(action).entityType(AuditEntityType.USER_ACCOUNT)
                .entityId(accountId).oldValues(oldValues).newValues(newValues).build());
    }
}
