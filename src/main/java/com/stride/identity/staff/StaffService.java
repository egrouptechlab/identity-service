package com.stride.identity.staff;

import com.stride.identity.platform.accesscontrol.Permission;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.account.AccountDirectory;
import com.stride.identity.platform.account.AccountLockoutReader;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.StaffChannelAccess;
import com.stride.identity.platform.account.StaffChannelAccessRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditCreations;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.ListFilter;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.dto.StatusCount;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import com.stride.identity.shared.exception.ConflictException;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.util.TextValues;
import com.stride.identity.shared.validation.ReasonValidator;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates and manages back-office staff accounts, global roles, and channel access. Access changes
 * revoke affected sessions and are audited; administrators cannot change their own access.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StaffService {
    private static final String STAFF = "STAFF";
    private static final String BACK_OFFICE = "BACK_OFFICE";
    static final String DEFAULT_SORT = "updated_at:desc";
    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            "username", "username",
            "status", "status",
            "created_at", "createdAt",
            "updated_at", "updatedAt");
    private final UserAccountRepository accounts;
    private final PersonRepository people;
    private final RoleRepository roles;
    private final RoleAssignmentRepository assignments;
    private final StaffChannelAccessRepository channels;
    private final AccountSessionControl sessions;
    private final CommunicationOutboxWriter communication;
    private final PasswordEncoder passwords;
    private final AuditWriter audit;
    private final Clock clock;
    private final AccountLockoutReader lockout;
    private final AuditCreations creations;
    private final AccountDirectory directory;

    /**
     * One page of staff, filtered and sorted in SQL on indexed {@code user_account} columns;
     * {@code totals} count every staff account by status, whatever the filter.
     */
    @Transactional(readOnly = true)
    public PagedResponse<StaffResponse> list(StaffListFilter filter) {
        filter.validate();
        Page<UserAccount> page = accounts.findAll(staffSpecification(filter), filter.pageable(SORT_PROPERTIES, DEFAULT_SORT));
        List<UserAccount> rows = page.getContent();
        Map<Long, StaffResponse.Actor> creators = creators(rows.stream().map(UserAccount::getId).toList());
        List<StaffResponse> items = rows.stream().map(account -> toResponse(account, creators.get(account.getId()))).toList();
        return PagedResponse.of(items, filter.getPage(), filter.getPageSize(), page.getTotalElements(),
                StatusCount.toTotals(accounts.countByStatus(STAFF)));
    }

    private static Specification<UserAccount> staffSpecification(StaffListFilter filter) {
        return (account, query, criteria) -> {
            List<Predicate> conditions = new java.util.ArrayList<>();
            conditions.add(criteria.equal(account.get("userType"), STAFF));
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

    @Transactional(readOnly = true)
    public StaffResponse get(long id) { return toResponse(requireStaff(id)); }

    @Transactional(readOnly = true)
    public List<RoleCatalogueResponse> roleOptions() {
        return roles.findByDeletedFalse().stream().map(role -> RoleCatalogueResponse.builder()
                        .code(role.getCode())
                        .name(role.getName())
                        .description(role.getDescription())
                        .audience(isMerchantRole(role.getCode()) ? "MERCHANT" : "STAFF")
                        .permissions(role.getPermissions().stream().map(Permission::getCode).sorted().toList())
                        .build())
                .sorted(Comparator.comparing(RoleCatalogueResponse::getCode)).toList();
    }

    @Transactional
    public StaffResponse create(StaffRequests.Create request, AccessSession actor) {
        String username = request.getUsername().trim().toLowerCase(Locale.ROOT);
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (accounts.findByUsername(username).isPresent()) throw ValidationException.duplicate("username", "Username is already used.");
        Optional<Person> phoneOwner = people.findFirstByPhoneNumberAndDeletedFalse(request.getPhoneNumber().trim());
        Optional<Person> emailOwner = people.findFirstByEmailAndDeletedFalse(email);
        if (phoneOwner.isPresent() && (emailOwner.isEmpty() || !phoneOwner.get().getId().equals(emailOwner.get().getId()))) {
            throw ValidationException.field("phoneNumber", "Phone number belongs to another person.");
        }
        Person person = emailOwner.orElseGet(() -> {
            Person fresh = new Person();
            fresh.setFirstName(request.getFirstName().trim());
            fresh.setMiddleName(request.getMiddleName());
            fresh.setLastName(request.getLastName().trim());
            fresh.setEmail(email);
            fresh.setPhoneNumber(request.getPhoneNumber().trim());
            return people.saveAndFlush(fresh);
        });
        if (accounts.findByUserTypeAndPersonId(STAFF, person.getId()).isPresent()) {
            throw ValidationException.duplicate("email", "This person already has a staff account.");
        }
        String password = RandomTokens.password(16);
        UserAccount account = new UserAccount();
        account.setUserType(STAFF);
        account.setPersonId(person.getId());
        account.setUsername(username);
        account.setPasswordHash(passwords.encode(password));
        account.setPasswordChangeRequired(true);
        account.setStatus(StatusCodes.ACTIVE);
        account.setCreatedAt(DbTime.now(clock));
        account.setUpdatedAt(account.getCreatedAt());
        accounts.saveAndFlush(account);
        communication.requestEmail("staff-credentials:" + account.getId(), email,
                "Your Stride staff username is " + username + " and your initial password is " + password
                        + ". Change it when you first sign in.");
        record(AuditAction.STAFF_CREATED, account, actor);
        log.info("Staff account created: accountId={}, actorId={}", account.getId(), actor.principalId());
        return toResponse(account);
    }

    @Transactional
    public StaffResponse update(long id, StaffRequests.Update request, AccessSession actor) {
        UserAccount account = requireStaff(id);
        requireOtherUser(account, actor);
        requireVersion(account, request.getUpdatedAt());
        Person person = requirePerson(account);
        if (request.getFirstName() != null) person.setFirstName(request.getFirstName().trim());
        if (request.getMiddleName() != null) person.setMiddleName(TextValues.trimOrNull(request.getMiddleName()));
        if (request.getLastName() != null) person.setLastName(request.getLastName().trim());
        if (request.getEmail() != null) person.setEmail(request.getEmail().trim().toLowerCase(Locale.ROOT));
        if (request.getPhoneNumber() != null) person.setPhoneNumber(request.getPhoneNumber().trim());
        people.save(person);
        touch(account);
        record(AuditAction.STAFF_UPDATED, account, actor);
        log.info("Staff profile updated: accountId={}, actorId={}", id, actor.principalId());
        return toResponse(account);
    }

    @Transactional
    public StaffResponse changeStatus(long id, StaffRequests.Status request, AccessSession actor) {
        UserAccount account = requireStaff(id);
        requireOtherUser(account, actor);
        requireVersion(account, request.getUpdatedAt());
        if (!List.of(StatusCodes.ACTIVE, StatusCodes.SUSPENDED).contains(request.getStatus())) {
            throw ValidationException.field("status", "Use ACTIVE or SUSPENDED.");
        }
        account.setStatus(request.getStatus());
        account.setStatusDescription(ReasonValidator.requireReason("reason", request.getReason()));
        touch(account);
        sessions.endAllSessions(id);
        record(AuditAction.STAFF_STATUS_CHANGED, account, actor);
        log.info("Staff status changed: accountId={}, status={}, actorId={}", id, account.getStatus(), actor.principalId());
        return toResponse(account);
    }

    @Transactional
    public StaffResponse assignRole(long id, String code, AccessSession actor) {
        UserAccount account = requireStaff(id);
        requireOtherUser(account, actor);
        Role role = requireStaffRole(code);
        if (globalRoles(id).stream().anyMatch(row -> row.getRole().getCode().equals(code))) {
            throw ValidationException.duplicate("roleCode", "This role is already assigned.");
        }
        RoleAssignment assignment = new RoleAssignment();
        assignment.setUserAccountId(id);
        assignment.setRole(role);
        assignments.save(assignment);
        touch(account);
        sessions.endAllSessions(id);
        record(AuditAction.STAFF_ROLE_ASSIGNED, account, actor);
        log.info("Staff role assigned: accountId={}, role={}, actorId={}", id, code, actor.principalId());
        return toResponse(account);
    }

    @Transactional
    public StaffResponse removeRole(long id, String code, AccessSession actor) {
        UserAccount account = requireStaff(id);
        requireOtherUser(account, actor);
        RoleAssignment assignment = globalRoles(id).stream().filter(row -> row.getRole().getCode().equals(code))
                .findFirst().orElseThrow(() -> new NotFoundException("Staff role not found."));
        assignment.setDeleted(true);
        touch(account);
        sessions.endAllSessions(id);
        record(AuditAction.STAFF_ROLE_REMOVED, account, actor);
        log.info("Staff role removed: accountId={}, role={}, actorId={}", id, code, actor.principalId());
        return toResponse(account);
    }

    @Transactional
    public StaffResponse setChannel(long id, StaffRequests.Channel request, AccessSession actor) {
        UserAccount account = requireStaff(id);
        requireOtherUser(account, actor);
        if (!BACK_OFFICE.equals(request.getChannel())) throw ValidationException.field("channel", "Use BACK_OFFICE.");
        if (!List.of(StatusCodes.ACTIVE, "BLOCKED").contains(request.getStatus())) {
            throw ValidationException.field("status", "Use ACTIVE or BLOCKED.");
        }
        StaffChannelAccess access = channels.findByUserAccountIdAndChannel(id, BACK_OFFICE).orElseGet(StaffChannelAccess::new);
        access.setUserAccountId(id);
        access.setChannel(BACK_OFFICE);
        access.setStatus(request.getStatus());
        access.setStatusDescription(ReasonValidator.requireReason("reason", request.getReason()));
        channels.save(access);
        touch(account);
        sessions.endAllSessions(id);
        record(AuditAction.STAFF_CHANNEL_CHANGED, account, actor);
        log.info("Staff channel changed: accountId={}, channel={}, status={}, actorId={}",
                id, request.getChannel(), request.getStatus(), actor.principalId());
        return toResponse(account);
    }

    /** Issues new temporary credentials and ends the account's existing sessions. */
    @Transactional
    public StaffResponse resetCredentials(long id, StaffRequests.ResetCredentials request, AccessSession actor) {
        UserAccount account = requireStaff(id);
        requireOtherUser(account, actor);
        requireVersion(account, request.getUpdatedAt());
        String reason = ReasonValidator.requireReason("reason", request.getReason());
        if (!StatusCodes.ACTIVE.equals(account.getStatus())) {
            throw ValidationException.field("status", "Reactivate the account before resetting its credentials.");
        }
        Person person = requirePerson(account);
        String password = RandomTokens.password(16);
        account.setPasswordHash(passwords.encode(password));
        account.setPasswordChangeRequired(true);
        touch(account);
        sessions.endAllSessions(id);
        communication.requestEmail("staff-credentials-reset:" + id + ":" + account.getVersionNumber(),
                person.getEmail(), "Your Stride staff username is " + account.getUsername()
                        + " and your new temporary password is " + password + ". Change it when you sign in.");
        audit.record(AuditEntry.performedBy(actor).action(AuditAction.STAFF_CREDENTIALS_RESET)
                .entityType(AuditEntityType.USER_ACCOUNT).entityId(id)
                .newValues(Map.of("reason", reason, "passwordChangeRequired", true)).build());
        log.info("Staff credentials reset: accountId={}, actorId={}", id, actor.principalId());
        return toResponse(account);
    }

    private List<RoleAssignment> globalRoles(long id) {
        return assignments.findByUserAccountIdAndDeletedFalseAndRole_DeletedFalse(id).stream()
                .filter(row -> row.getOrganisationId() == null).toList();
    }

    private Role requireStaffRole(String code) {
        if (isMerchantRole(code)) throw ValidationException.field("roleCode", "Choose a staff role.");
        return roles.findByCodeAndDeletedFalse(code).orElseThrow(() -> ValidationException.field("roleCode", "Role not found."));
    }

    private static boolean isMerchantRole(String code) { return code != null && code.startsWith("MERCHANT_"); }

    private UserAccount requireStaff(long id) {
        UserAccount account = accounts.findById(id).orElseThrow(() -> new NotFoundException("Staff account not found."));
        if (!STAFF.equals(account.getUserType())) throw new NotFoundException("Staff account not found.");
        return account;
    }

    private Person requirePerson(UserAccount account) {
        return people.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new NotFoundException("Staff person not found."));
    }

    private static void requireOtherUser(UserAccount account, AccessSession actor) {
        if (account.getId().equals(actor.principalId())) throw new ForbiddenException("Ask another admin to change your access.");
    }

    private static void requireVersion(UserAccount account, Instant expected) {
        if (expected == null || !expected.equals(account.getUpdatedAt())) {
            throw new ConflictException("This staff account changed since you loaded it. Refresh and try again.");
        }
    }

    private void touch(UserAccount account) {
        Instant now = DbTime.now(clock);
        account.setUpdatedAt(account.getUpdatedAt() != null && !now.isAfter(account.getUpdatedAt())
                ? account.getUpdatedAt().plusSeconds(1) : now);
        accounts.save(account);
    }

    private void record(AuditAction action, UserAccount account, AccessSession actor) {
        audit.record(AuditEntry.performedBy(actor).action(action).entityType(AuditEntityType.USER_ACCOUNT)
                .entityId(account.getId()).newValues(Map.of("status", account.getStatus())).build());
    }

    /** Staff account id -> the administrator who created it, in two queries for the whole list. */
    private Map<Long, StaffResponse.Actor> creators(List<Long> accountIds) {
        Map<Long, AuditLog> created = creations.firstByEntity(AuditEntityType.USER_ACCOUNT, accountIds, AuditAction.STAFF_CREATED);
        Map<Long, String> names = directory.fullNames(created.values().stream().map(AuditLog::getUserAccountId).toList());
        Map<Long, StaffResponse.Actor> creators = new java.util.HashMap<>();
        created.forEach((accountId, row) -> creators.put(accountId,
                StaffResponse.Actor.builder().id(row.getUserAccountId()).name(names.get(row.getUserAccountId()))
                        .at(row.getCreatedAt()).build()));
        return creators;
    }

    private StaffResponse toResponse(UserAccount account) {
        return toResponse(account, creators(List.of(account.getId())).get(account.getId()));
    }

    private StaffResponse toResponse(UserAccount account, StaffResponse.Actor createdBy) {
        Person person = requirePerson(account);
        List<RoleAssignment> active = globalRoles(account.getId());
        List<StaffResponse.Role> roleViews = active.stream()
                .map(row -> new StaffResponse.Role(row.getRole().getCode(), row.getRole().getName())).toList();
        List<String> permissionCodes = active.stream().flatMap(row -> row.getRole().getPermissions().stream())
                .map(Permission::getCode).distinct().sorted().toList();
        List<StaffResponse.Channel> access = channels.findByUserAccountId(account.getId()).stream()
                .map(row -> new StaffResponse.Channel(row.getChannel(), row.getStatus(), row.getStatusDescription())).toList();
        String phone = person.getPhoneNumber();
        String masked = phone == null ? null : phone.length() <= 4 ? "****" : "*".repeat(phone.length() - 4) + phone.substring(phone.length() - 4);
        return StaffResponse.builder()
                .id(account.getId())
                .username(account.getUsername())
                .firstName(person.getFirstName())
                .middleName(person.getMiddleName())
                .lastName(person.getLastName())
                .email(person.getEmail())
                .phoneNumberMasked(masked)
                .status(account.getStatus())
                .statusDescription(account.getStatusDescription())
                .locked(lockout.isLocked(account.getId(), account.getUsername()))
                .passwordChangeRequired(account.isPasswordChangeRequired())
                .roles(roleViews)
                .permissions(permissionCodes)
                .channelAccess(access)
                .createdBy(createdBy)
                .createdAt(account.getCreatedAt())
                .updatedAt(account.getUpdatedAt())
                .build();
    }
}
