package com.stride.identity.staff;

import com.stride.identity.platform.accesscontrol.Permission;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.StaffChannelAccess;
import com.stride.identity.platform.account.StaffChannelAccessRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.PagedResponse;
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

    @Transactional(readOnly = true)
    public PagedResponse<StaffResponse> list(int page, int pageSize, String search, String status,
                                            String roleCode, String channelStatus, String sort) {
        if (page < 1 || pageSize < 1 || pageSize > 100) throw ValidationException.field("page", "Use a valid page and page size up to 100.");
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<StaffResponse> all = accounts.findByUserType(STAFF).stream().map(this::toResponse).toList();
        Map<String, Long> totals = all.stream().collect(java.util.stream.Collectors.groupingBy(StaffResponse::getStatus,
                java.util.stream.Collectors.counting()));
        Comparator<StaffResponse> order = switch (sort == null ? "" : sort) {
            case "name:asc" -> Comparator.comparing(StaffResponse::getFirstName).thenComparing(StaffResponse::getId);
            case "name:desc" -> Comparator.comparing(StaffResponse::getFirstName).reversed().thenComparing(StaffResponse::getId);
            case "status:asc" -> Comparator.comparing(StaffResponse::getStatus).thenComparing(StaffResponse::getId);
            case "status:desc" -> Comparator.comparing(StaffResponse::getStatus).reversed().thenComparing(StaffResponse::getId);
            case "updated_at:asc" -> Comparator.comparing(StaffResponse::getUpdatedAt).thenComparing(StaffResponse::getId);
            default -> Comparator.comparing(StaffResponse::getUpdatedAt).reversed().thenComparing(StaffResponse::getId);
        };
        List<StaffResponse> matches = all.stream()
                .filter(row -> term.isEmpty() || (row.getUsername() + " " + row.getFirstName() + " " + row.getLastName() + " " + row.getEmail()).toLowerCase(Locale.ROOT).contains(term))
                .filter(row -> status == null || status.isBlank() || status.equals(row.getStatus()))
                .filter(row -> roleCode == null || roleCode.isBlank() || row.getRoles().stream().anyMatch(role -> role.code().equals(roleCode)))
                .filter(row -> channelStatus == null || channelStatus.isBlank() || row.getChannelAccess().stream()
                        .filter(access -> BACK_OFFICE.equals(access.channel())).findFirst()
                        .map(access -> access.status().equals(channelStatus))
                        .orElse(StatusCodes.ACTIVE.equals(channelStatus)))
                .sorted(order).toList();
        int from = (int) Math.min((long) matches.size(), ((long) page - 1) * pageSize);
        return PagedResponse.of(matches.subList(from, Math.min(matches.size(), from + pageSize)), page, pageSize, matches.size(), totals);
    }

    @Transactional(readOnly = true)
    public StaffResponse get(long id) { return toResponse(requireStaff(id)); }

    @Transactional(readOnly = true)
    public List<RoleCatalogueResponse> roleOptions() {
        return roles.findByDeletedFalse().stream().map(role -> new RoleCatalogueResponse(role.getCode(), role.getName(),
                role.getDescription(), isMerchantRole(role.getCode()) ? "MERCHANT" : "STAFF",
                role.getPermissions().stream().map(Permission::getCode).sorted().toList()))
                .sorted(Comparator.comparing(RoleCatalogueResponse::code)).toList();
    }

    @Transactional
    public StaffResponse create(StaffRequests.Create request, AccessSession actor) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (accounts.findByUsername(username).isPresent()) throw ValidationException.duplicate("username", "Username is already used.");
        Optional<Person> phoneOwner = people.findFirstByPhoneNumberAndDeletedFalse(request.phoneNumber().trim());
        Optional<Person> emailOwner = people.findFirstByEmailAndDeletedFalse(email);
        if (phoneOwner.isPresent() && (emailOwner.isEmpty() || !phoneOwner.get().getId().equals(emailOwner.get().getId()))) {
            throw ValidationException.field("phoneNumber", "Phone number belongs to another person.");
        }
        Person person = emailOwner.orElseGet(() -> {
            Person fresh = new Person();
            fresh.setFirstName(request.firstName().trim());
            fresh.setMiddleName(request.middleName());
            fresh.setLastName(request.lastName().trim());
            fresh.setEmail(email);
            fresh.setPhoneNumber(request.phoneNumber().trim());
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
        requireVersion(account, request.updatedAt());
        Person person = requirePerson(account);
        if (request.firstName() != null) person.setFirstName(request.firstName().trim());
        if (request.middleName() != null) person.setMiddleName(TextValues.trimOrNull(request.middleName()));
        if (request.lastName() != null) person.setLastName(request.lastName().trim());
        if (request.email() != null) person.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        if (request.phoneNumber() != null) person.setPhoneNumber(request.phoneNumber().trim());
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
        requireVersion(account, request.updatedAt());
        if (!List.of(StatusCodes.ACTIVE, StatusCodes.SUSPENDED).contains(request.status())) {
            throw ValidationException.field("status", "Use ACTIVE or SUSPENDED.");
        }
        account.setStatus(request.status());
        account.setStatusDescription(ReasonValidator.requireReason("reason", request.reason()));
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
        if (!BACK_OFFICE.equals(request.channel())) throw ValidationException.field("channel", "Use BACK_OFFICE.");
        if (!List.of(StatusCodes.ACTIVE, "BLOCKED").contains(request.status())) {
            throw ValidationException.field("status", "Use ACTIVE or BLOCKED.");
        }
        StaffChannelAccess access = channels.findByUserAccountIdAndChannel(id, BACK_OFFICE).orElseGet(StaffChannelAccess::new);
        access.setUserAccountId(id);
        access.setChannel(BACK_OFFICE);
        access.setStatus(request.status());
        access.setStatusDescription(ReasonValidator.requireReason("reason", request.reason()));
        channels.save(access);
        touch(account);
        sessions.endAllSessions(id);
        record(AuditAction.STAFF_CHANNEL_CHANGED, account, actor);
        log.info("Staff channel changed: accountId={}, channel={}, status={}, actorId={}",
                id, request.channel(), request.status(), actor.principalId());
        return toResponse(account);
    }

    /** Issues new temporary credentials and ends the account's existing sessions. */
    @Transactional
    public StaffResponse resetCredentials(long id, StaffRequests.ResetCredentials request, AccessSession actor) {
        UserAccount account = requireStaff(id);
        requireOtherUser(account, actor);
        requireVersion(account, request.updatedAt());
        String reason = ReasonValidator.requireReason("reason", request.reason());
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

    private StaffResponse toResponse(UserAccount account) {
        Person person = requirePerson(account);
        List<StaffResponse.Role> roleViews = globalRoles(account.getId()).stream()
                .map(row -> new StaffResponse.Role(row.getRole().getCode(), row.getRole().getName())).toList();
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
                .roles(roleViews)
                .channelAccess(access)
                .createdAt(account.getCreatedAt())
                .updatedAt(account.getUpdatedAt())
                .build();
    }
}
