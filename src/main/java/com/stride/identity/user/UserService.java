package com.stride.identity.user;

import com.stride.identity.platform.accesscontrol.Permission;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.account.AccountCodes;
import com.stride.identity.platform.account.AccountDirectory;
import com.stride.identity.platform.account.AccountLockoutReader;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.account.UserChannelAccess;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditCreations;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.NewPerson;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.person.PersonService;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ListFilter;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.dto.StatusCount;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.util.RowVersions;
import com.stride.identity.shared.util.TextValues;
import com.stride.identity.shared.validation.ReasonValidator;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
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
    static final String DEFAULT_SORT = "updated_at:desc";
    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            "username", "username",
            "status", "status",
            "created_at", "createdAt",
            "updated_at", "updatedAt");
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
    private final AccountLockoutReader lockout;
    private final AuditCreations creations;
    private final AccountDirectory directory;

    /**
     * One page of back-office users, filtered and sorted in SQL on indexed {@code user_account}
     * columns, with people, roles, channel access and creators loaded once for the page.
     * {@code totals} count every back-office user by status, whatever the filter.
     */
    @Transactional(readOnly = true)
    public PagedResponse<UserResponse> list(UserListFilter filter) {
        filter.validate();
        Page<UserAccount> page = userAccountRepository.findAll(specification(filter), filter.pageable(SORT_PROPERTIES, DEFAULT_SORT));
        return PagedResponse.of(toResponses(page.getContent()), filter.getPage(), filter.getPageSize(), page.getTotalElements(),
                StatusCount.toTotals(userAccountRepository.countByStatus(AccountCodes.BACK_OFFICE_USER_TYPE)));
    }

    @Transactional(readOnly = true)
    public UserResponse get(long id) {
        return toResponse(requireUser(id));
    }

    @Transactional(readOnly = true)
    public List<RoleCatalogueResponse> roleOptions() {
        return roleRepository.findByDeletedFalse().stream().map(role -> RoleCatalogueResponse.builder()
                        .code(role.getCode())
                        .name(role.getName())
                        .description(role.getDescription())
                        .audience(isMerchantRole(role.getCode()) ? "MERCHANT" : "STAFF")
                        .permissions(permissionCodes(List.of(role)))
                        .build())
                .sorted(Comparator.comparing(RoleCatalogueResponse::getCode)).toList();
    }

    /** Creates an active account that must change the emailed temporary password at first sign-in. */
    @Transactional
    public UserResponse create(UserCreateRequest request, AccessSession actor) {
        String username = TextValues.lowerCaseOrNull(request.getUsername());
        if (userAccountRepository.findByUsername(username).isPresent()) {
            throw ValidationException.duplicate("username", "Username is already used.");
        }
        Person person = personService.findOrCreateAccountHolder(NewPerson.builder()
                .firstName(request.getFirstName())
                .middleName(request.getMiddleName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .phoneNumber(request.getPhoneNumber())
                .build());
        if (userAccountRepository.findByUserTypeAndPersonId(AccountCodes.BACK_OFFICE_USER_TYPE, person.getId()).isPresent()) {
            throw ValidationException.duplicate("email", "This person already has a back-office account.");
        }
        String password = RandomTokens.password(TEMPORARY_PASSWORD_LENGTH);
        UserAccount account = userAccountRepository.saveAndFlush(newAccount(person.getId(), username, passwords.encode(password)));
        communication.requestEmail("staff-credentials:" + account.getId(), person.getEmail(),
                "Your Stride username is " + username + " and your initial password is " + password
                        + ". Change it when you first sign in.");
        record(AuditAction.STAFF_CREATED, account.getId(), actor,
                Map.of("username", username, "status", account.getStatus()));
        log.info("[Users][Create] account created: accountId={}, actorId={}", account.getId(), actor.getPrincipalId());
        return toResponse(account);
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
        List<String> changed = new ArrayList<>();
        if (request.getFirstName() != null) {
            person.setFirstName(request.getFirstName().trim());
            changed.add("firstName");
        }
        if (request.getMiddleName() != null) {
            person.setMiddleName(TextValues.trimOrNull(request.getMiddleName()));
            changed.add("middleName");
        }
        if (request.getLastName() != null) {
            person.setLastName(request.getLastName().trim());
            changed.add("lastName");
        }
        personService.changeContact(person, request.getEmail(), request.getPhoneNumber());
        if (request.getEmail() != null) changed.add("email");
        if (request.getPhoneNumber() != null) changed.add("phoneNumber");
        person.setUpdatedAt(DbTime.now(clock));
        personRepository.save(person);
        touch(account);
        record(AuditAction.STAFF_UPDATED, id, actor, Map.of("changedFields", changed));
        log.info("[Users][Update] profile updated: accountId={}, fields={}, actorId={}", id, changed, actor.getPrincipalId());
        return toResponse(account);
    }

    @Transactional
    public UserResponse changeStatus(long id, UserStatusRequest request, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        RowVersions.requireCurrent(account.getUpdatedAt(), request.getUpdatedAt(), STALE_USER);
        if (!List.of(StatusCodes.ACTIVE, StatusCodes.SUSPENDED).contains(request.getStatus())) {
            throw ValidationException.field("status", "Use ACTIVE or SUSPENDED.");
        }
        String reason = ReasonValidator.requireReason("reason", request.getReason());
        String previous = account.getStatus();
        account.setStatus(request.getStatus());
        account.setStatusDescription(reason);
        touch(account);
        sessions.endAllSessions(id);
        record(AuditAction.STAFF_STATUS_CHANGED, id, actor, Map.of("status", previous), Map.of("status", account.getStatus(), "reason", reason));
        log.info("[Users][Status] status changed: accountId={}, status={}, actorId={}", id, account.getStatus(), actor.getPrincipalId());
        return toResponse(account);
    }

    @Transactional
    public UserResponse assignRole(long id, String code, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        Role role = requireBackOfficeRole(code);
        if (globalRoles(id).stream().anyMatch(row -> row.getRole().getCode().equals(code))) {
            throw ValidationException.duplicate("roleCode", "This role is already assigned.");
        }
        RoleAssignment assignment = new RoleAssignment();
        assignment.setUserAccountId(id);
        assignment.setRole(role);
        roleAssignmentRepository.save(assignment);
        touch(account);
        sessions.endAllSessions(id);
        record(AuditAction.STAFF_ROLE_ASSIGNED, id, actor, Map.of("roleCode", code));
        log.info("[Users][Roles] role assigned: accountId={}, role={}, actorId={}", id, code, actor.getPrincipalId());
        return toResponse(account);
    }

    @Transactional
    public UserResponse removeRole(long id, String code, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        RoleAssignment assignment = globalRoles(id).stream().filter(row -> row.getRole().getCode().equals(code))
                .findFirst().orElseThrow(() -> new NotFoundException("Role assignment not found."));
        assignment.setDeleted(true);
        assignment.setUpdatedAt(DbTime.now(clock));
        touch(account);
        sessions.endAllSessions(id);
        record(AuditAction.STAFF_ROLE_REMOVED, id, actor, Map.of("roleCode", code));
        log.info("[Users][Roles] role removed: accountId={}, role={}, actorId={}", id, code, actor.getPrincipalId());
        return toResponse(account);
    }

    /** Sets the user's back-office channel to {@code ACTIVE} or {@code BLOCKED}; a blocked user's roles grant nothing. */
    @Transactional
    public UserResponse setChannelAccess(long id, UserChannelAccessRequest request, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        if (!AccountCodes.BACK_OFFICE_CHANNEL.equals(request.getChannel())) {
            throw ValidationException.field("channel", "Use BACK_OFFICE.");
        }
        if (!List.of(StatusCodes.ACTIVE, AccountCodes.CHANNEL_BLOCKED).contains(request.getStatus())) {
            throw ValidationException.field("status", "Use ACTIVE or BLOCKED.");
        }
        String reason = ReasonValidator.requireReason("reason", request.getReason());
        UserChannelAccess access = userChannelAccessRepository.findByUserAccountIdAndChannel(id, AccountCodes.BACK_OFFICE_CHANNEL)
                .orElseGet(UserChannelAccess::new);
        access.setUserAccountId(id);
        access.setChannel(AccountCodes.BACK_OFFICE_CHANNEL);
        access.setStatus(request.getStatus());
        access.setStatusDescription(reason);
        access.setUpdatedAt(DbTime.now(clock));
        userChannelAccessRepository.save(access);
        touch(account);
        sessions.endAllSessions(id);
        record(AuditAction.STAFF_CHANNEL_CHANGED, id, actor,
                Map.of("channel", AccountCodes.BACK_OFFICE_CHANNEL, "status", request.getStatus(), "reason", reason));
        log.info("[Users][Channel] channel access changed: accountId={}, channel={}, status={}, actorId={}",
                id, AccountCodes.BACK_OFFICE_CHANNEL, request.getStatus(), actor.getPrincipalId());
        return toResponse(account);
    }

    /** Issues a new temporary password by email and ends the account's existing sessions. */
    @Transactional
    public UserResponse resetCredentials(long id, UserCredentialsResetRequest request, AccessSession actor) {
        UserAccount account = requireUser(id);
        requireOtherUser(account, actor);
        RowVersions.requireCurrent(account.getUpdatedAt(), request.getUpdatedAt(), STALE_USER);
        String reason = ReasonValidator.requireReason("reason", request.getReason());
        if (!StatusCodes.ACTIVE.equals(account.getStatus())) {
            throw ValidationException.field("status", "Reactivate the account before resetting its credentials.");
        }
        Person person = requirePerson(account);
        String password = RandomTokens.password(TEMPORARY_PASSWORD_LENGTH);
        account.setPasswordHash(passwords.encode(password));
        account.setPasswordChangeRequired(true);
        touch(account);
        sessions.endAllSessions(id);
        communication.requestEmail("staff-credentials-reset:" + id + ":" + account.getVersionNumber(),
                person.getEmail(), "Your Stride username is " + account.getUsername()
                        + " and your new temporary password is " + password + ". Change it when you sign in.");
        record(AuditAction.STAFF_CREDENTIALS_RESET, id, actor, Map.of("reason", reason, "passwordChangeRequired", true));
        log.info("[Users][Credentials] credentials reset: accountId={}, actorId={}", id, actor.getPrincipalId());
        return toResponse(account);
    }

    private static Specification<UserAccount> specification(UserListFilter filter) {
        return (account, query, criteria) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(criteria.equal(account.get("userType"), AccountCodes.BACK_OFFICE_USER_TYPE));
            if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
                conditions.add(criteria.equal(account.get("status"), filter.getStatus().trim()));
            }
            if (filter.getFrom() != null) conditions.add(criteria.greaterThanOrEqualTo(account.get("createdAt"), filter.getFrom()));
            if (filter.getTo() != null) conditions.add(criteria.lessThan(account.get("createdAt"), filter.getTo()));
            if (filter.searchPattern() != null) {
                conditions.add(criteria.like(account.get("username"), filter.searchPattern(), ListFilter.LIKE_ESCAPE));
            }
            return criteria.and(conditions.toArray(Predicate[]::new));
        };
    }

    private UserAccount newAccount(long personId, String username, String passwordHash) {
        UserAccount account = new UserAccount();
        account.setUserType(AccountCodes.BACK_OFFICE_USER_TYPE);
        account.setPersonId(personId);
        account.setUsername(username);
        account.setPasswordHash(passwordHash);
        account.setPasswordChangeRequired(true);
        account.setStatus(StatusCodes.ACTIVE);
        account.setCreatedAt(DbTime.now(clock));
        account.setUpdatedAt(account.getCreatedAt());
        return account;
    }

    private List<RoleAssignment> globalRoles(long id) {
        return roleAssignmentRepository.findActiveByUserAccountId(id).stream()
                .filter(row -> row.getOrganisationId() == null).toList();
    }

    private Role requireBackOfficeRole(String code) {
        if (isMerchantRole(code)) throw ValidationException.field("roleCode", "Choose a back-office role.");
        return roleRepository.findByCodeAndDeletedFalse(code).orElseThrow(() -> ValidationException.field("roleCode", "Role not found."));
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
        if (actor.isUser() && account.getId().equals(actor.getPrincipalId())) {
            throw new ForbiddenException("Ask another admin to change your access.");
        }
    }

    private void touch(UserAccount account) {
        account.setUpdatedAt(RowVersions.nextUpdatedAt(account.getUpdatedAt(), clock));
        userAccountRepository.save(account);
    }

    private void record(AuditAction action, long accountId, AccessSession actor, Map<String, ?> newValues) {
        record(action, accountId, actor, null, newValues);
    }

    private void record(AuditAction action, long accountId, AccessSession actor, Map<String, ?> oldValues, Map<String, ?> newValues) {
        audit.record(AuditEntry.performedBy(actor).action(action).entityType(AuditEntityType.USER_ACCOUNT)
                .entityId(accountId).oldValues(oldValues).newValues(newValues).build());
    }

    private UserResponse toResponse(UserAccount account) {
        return toResponses(List.of(account)).getFirst();
    }

    /** Responses for a page of accounts in a fixed number of queries, plus one lockout read per account. */
    private List<UserResponse> toResponses(List<UserAccount> page) {
        if (page.isEmpty()) {
            return List.of();
        }
        List<Long> ids = page.stream().map(UserAccount::getId).toList();
        Map<Long, Person> persons = personRepository.findAllById(page.stream().map(UserAccount::getPersonId).distinct().toList()).stream()
                .filter(person -> !person.isDeleted())
                .collect(Collectors.toMap(Person::getId, Function.identity()));
        Map<Long, List<RoleAssignment>> rolesByAccount = groupByAccount(
                roleAssignmentRepository.findActiveGlobalByUserAccountIdIn(ids),
                RoleAssignment::getUserAccountId);
        Map<Long, List<UserChannelAccess>> channelsByAccount = groupByAccount(userChannelAccessRepository.findByUserAccountIdIn(ids),
                UserChannelAccess::getUserAccountId);
        Map<Long, UserResponse.Actor> creators = creators(ids);
        return page.stream().map(account -> {
            Person person = persons.get(account.getPersonId());
            if (person == null) {
                throw new NotFoundException("Person not found.");
            }
            return toResponse(account, person, rolesByAccount.getOrDefault(account.getId(), List.of()),
                    channelsByAccount.getOrDefault(account.getId(), List.of()), creators.get(account.getId()));
        }).toList();
    }

    private UserResponse toResponse(UserAccount account, Person person, List<RoleAssignment> active,
                                    List<UserChannelAccess> access, UserResponse.Actor createdBy) {
        return UserResponse.builder()
                .id(account.getId())
                .username(account.getUsername())
                .firstName(person.getFirstName())
                .middleName(person.getMiddleName())
                .lastName(person.getLastName())
                .email(person.getEmail())
                .phoneNumberMasked(TextValues.maskPhone(person.getPhoneNumber()))
                .status(account.getStatus())
                .statusDescription(account.getStatusDescription())
                .locked(lockout.isLocked(account.getId()))
                .passwordChangeRequired(account.isPasswordChangeRequired())
                .roles(active.stream().map(row -> new UserResponse.Role(row.getRole().getCode(), row.getRole().getName())).toList())
                .permissions(permissionCodes(active.stream().map(RoleAssignment::getRole).toList()))
                .channelAccess(access.stream()
                        .map(row -> new UserResponse.Channel(row.getChannel(), row.getStatus(), row.getStatusDescription())).toList())
                .createdBy(createdBy)
                .createdAt(account.getCreatedAt())
                .updatedAt(account.getUpdatedAt())
                .build();
    }

    private static List<String> permissionCodes(Collection<Role> granted) {
        return granted.stream().flatMap(role -> role.getPermissions().stream())
                .map(Permission::getCode).distinct().sorted().toList();
    }

    private static <T> Map<Long, List<T>> groupByAccount(List<T> rows, Function<T, Long> accountId) {
        return rows.stream().collect(Collectors.groupingBy(accountId, LinkedHashMap::new, Collectors.toList()));
    }

    /** Account id -> the administrator who created it, in three queries for the whole page. */
    private Map<Long, UserResponse.Actor> creators(List<Long> accountIds) {
        Map<Long, AuditLog> created = creations.firstByEntity(AuditEntityType.USER_ACCOUNT, accountIds, AuditAction.STAFF_CREATED);
        Map<Long, String> names = directory.fullNames(created.values().stream().map(AuditLog::getUserAccountId).toList());
        Map<Long, UserResponse.Actor> creators = new HashMap<>();
        created.forEach((accountId, row) -> creators.put(accountId,
                UserResponse.Actor.builder().id(row.getUserAccountId()).name(names.get(row.getUserAccountId()))
                        .at(row.getCreatedAt()).build()));
        return creators;
    }
}
