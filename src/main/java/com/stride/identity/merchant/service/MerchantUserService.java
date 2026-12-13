package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import com.stride.identity.merchant.dto.MerchantUserListFilter;
import com.stride.identity.merchant.dto.MerchantUserListResponse;
import com.stride.identity.merchant.dto.MerchantUserResponse;
import com.stride.identity.merchant.dto.MerchantUserStatusRequest;
import com.stride.identity.merchant.dto.MerchantUserUpdateRequest;
import com.stride.identity.merchant.dto.RoleOptionResponse;

import com.stride.identity.merchant.mapper.MerchantUserMapper;
import com.stride.identity.merchant.repository.MerchantUserSpecifications;
import com.stride.identity.shared.dto.StatusCount;
import org.springframework.data.domain.Page;
import com.stride.identity.merchant.model.MerchantAccessCodes;
import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.platform.accesscontrol.Permission;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.merchant.model.StatusAction;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.merchant.model.MerchantReferenceCodes;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditFields;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditLogRepository;
import com.stride.identity.platform.account.AccountLockoutReader;
import com.stride.identity.shared.exception.ConflictException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.util.TextValues;
import com.stride.identity.shared.validation.ReasonValidator;
import java.time.Clock;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A merchant's own portal users (ONB-09). A "merchant user" is an {@code organisation_user} link
 * between the merchant and a {@code user_account}; one person may belong to several merchants.
 * Access changes queue session revocation in the same transaction; Redis delivery follows commit.
 */
@Service
@RequiredArgsConstructor
public class MerchantUserService {

    private static final String USER_NOT_FOUND = "User not found.";
    static final String DEFAULT_SORT = "created_at:asc";
    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            "created_at", "createdAt",
            "updated_at", "updatedAt",
            "status", "status");
    /** Long enough to clear {@code PasswordChangeService}'s minimum with margin. */
    private static final int INITIAL_PASSWORD_LENGTH = 16;

    private final MerchantLookup merchantLookup;
    private final PersonRepository personRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrganisationUserRepository organisationUserRepository;
    private final OrganisationPersonRepository organisationPersonRepository;
    private final RoleRepository roleRepository;
    private final RoleAssignmentRepository roleAssignmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final MerchantUserCredentialsNotifier credentialsNotifier;
    private final AuditWriter auditWriter;
    private final Clock clock;
    private final AccountSessionControl accountSessions;
    private final MerchantUserMapper merchantUserMapper;
    private final AccountLockoutReader signInLockout;
    private final AuditLogRepository auditLogs;

    @Transactional(readOnly = true)
    public MerchantUserListResponse list(final long merchantId) {
        return list(merchantId, MerchantUserListFilter.builder().build());
    }

    /**
     * One page of the merchant's users, filtered and sorted in SQL, with totals by membership
     * status over all of them. Ownership and creators are loaded once for the page, not per user.
     */
    @Transactional(readOnly = true)
    public MerchantUserListResponse list(final long merchantId, final MerchantUserListFilter filter) {
        merchantLookup.require(merchantId);
        filter.validate();
        Page<OrganisationUser> page = organisationUserRepository.findAll(
                MerchantUserSpecifications.forMerchant(merchantId, filter), filter.pageable(SORT_PROPERTIES, DEFAULT_SORT));
        List<OrganisationUser> links = page.getContent();
        Set<Long> ownerPersonIds = links.isEmpty() ? Set.of() : beneficialOwnerPersonIds(merchantId);
        Map<Long, MerchantUserResponse.CreatedBy> creators = creators(links.stream().map(OrganisationUser::getId).toList());
        return MerchantUserListResponse.builder()
                .items(links.stream().map(link -> toResponse(merchantId, link, ownerPersonIds, creators.get(link.getId()))).toList())
                .page(filter.getPage())
                .pageSize(filter.getPageSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .totals(StatusCount.toTotals(organisationUserRepository.countByStatus(merchantId)))
                .roles(roleOptions())
                .build();
    }

    /**
     * Adds a user to the merchant. An existing person or account (matched by email) is reused;
     * a new account is active immediately, with a generated password delivered by SMS (if a
     * phone number is on file) or email, and must be changed at first sign-in.
     */
    @Transactional
    public MerchantUserResponse create(final long merchantId, final MerchantUserCreateRequest request, final AccessSession actor) {
        merchantLookup.require(merchantId);
        List<Role> roles = resolveRoles(request.getRoles());
        String email = TextValues.lowerCaseOrNull(request.getEmail());
        Person person = findOrCreatePerson(request, email);
        UserAccount account = findOrCreateAccount(merchantId, person, email);
        OrganisationUser link = createLink(merchantId, account, request.getJobTitle());
        replaceRoles(merchantId, account.getId(), roles);
        recordAudit(AuditAction.MERCHANT_USER_CREATED, merchantId, link.getId(), actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, account.getId(), AuditFields.STATUS, StatusCodes.ACTIVE));
        return toResponse(merchantId, link);
    }

    @Transactional
    public MerchantUserResponse update(final long merchantId, final long linkId, final MerchantUserUpdateRequest request, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        requireCurrentVersion(link, request.updatedAt());
        if (request.roles() != null) {
            replaceRoles(merchantId, link.getUserAccountId(), resolveRoles(request.roles()));
            accountSessions.endAllSessions(link.getUserAccountId());
        }
        if (request.jobTitle() != null) {
            link.setJobTitle(TextValues.trimOrNull(request.jobTitle()));
        }
        markUpdatedAndSave(link);
        recordAudit(AuditAction.MERCHANT_USER_ROLES_CHANGED, merchantId, linkId, actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, link.getUserAccountId()));
        return toResponse(merchantId, link);
    }

    @Transactional
    public MerchantUserResponse changeStatus(final long merchantId, final long linkId, final MerchantUserStatusRequest request, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        requireCurrentVersion(link, request.updatedAt());
        StatusAction action = StatusAction.parse(request.action(), StatusAction.SUSPEND, StatusAction.REACTIVATE);
        String reason = ReasonValidator.requireReason("reason", request.reason());
        if (action == StatusAction.SUSPEND && StatusCodes.SUSPENDED.equals(link.getStatus())) {
            throw ValidationException.field("action", "This user is already suspended.");
        }
        if (action == StatusAction.REACTIVATE && !StatusCodes.SUSPENDED.equals(link.getStatus())) {
            throw ValidationException.field("action", "Only a suspended user can be reactivated.");
        }

        link.setStatus(action.resultingStatus());
        link.setStatusDescription(action == StatusAction.SUSPEND ? reason : null);
        markUpdatedAndSave(link);
        accountSessions.endAllSessions(link.getUserAccountId());
        AuditAction auditAction = action == StatusAction.SUSPEND ? AuditAction.MERCHANT_USER_SUSPENDED : AuditAction.MERCHANT_USER_REACTIVATED;
        recordAudit(auditAction, merchantId, linkId, actor, Map.of(AuditFields.STATUS, link.getStatus()));
        return toResponse(merchantId, link);
    }

    /** Removes the user from this merchant only; their account and other merchants are untouched. */
    @Transactional
    public void remove(final long merchantId, final long linkId, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        link.setDeleted(true);
        markUpdatedAndSave(link);
        roleAssignmentRepository.findByUserAccountIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(link.getUserAccountId(), merchantId)
                .forEach(assignment -> assignment.setDeleted(true));
        accountSessions.endAllSessions(link.getUserAccountId());
        recordAudit(AuditAction.MERCHANT_USER_REMOVED, merchantId, linkId, actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, link.getUserAccountId()));
    }

    @Transactional
    public MerchantUserResponse requirePasswordChange(final long merchantId, final long linkId, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        UserAccount account = requireAccount(link.getUserAccountId());
        account.setPasswordChangeRequired(true);
        userAccountRepository.save(account);
        accountSessions.endAllSessions(account.getId());
        recordAudit(AuditAction.MERCHANT_USER_PASSWORD_CHANGE_REQUIRED, merchantId, linkId, actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, account.getId()));
        return toResponse(merchantId, link);
    }

    /** Clears a sign-in lockout caused by too many wrong passwords. */
    @Transactional
    public MerchantUserResponse unlock(final long merchantId, final long linkId, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        UserAccount account = requireAccount(link.getUserAccountId());
        accountSessions.clearSignInLockout(account.getId(), account.getUsername());
        recordAudit(AuditAction.MERCHANT_USER_UNLOCKED, merchantId, linkId, actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, account.getId()));
        return toResponse(merchantId, link);
    }

    /** Regenerates this merchant user's password and re-delivers it; the old password stops working at once. */
    @Transactional
    public MerchantUserResponse resendCredentials(final long merchantId, final long linkId, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        if (!StatusCodes.ACTIVE.equals(link.getStatus())) {
            throw ValidationException.field("status", "Reactivate the merchant user before resending credentials.");
        }
        UserAccount account = requireAccount(link.getUserAccountId());
        Person person = personRepository.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new NotFoundException("Person not found."));
        String password = RandomTokens.password(INITIAL_PASSWORD_LENGTH);
        account.setPasswordHash(passwordEncoder.encode(password));
        account.setPasswordChangeRequired(true);
        userAccountRepository.save(account);
        accountSessions.endAllSessions(account.getId());
        credentialsNotifier.sendCredentials(account.getId(), account.getUsername(), password, person.getEmail(), person.getPhoneNumber());
        recordAudit(AuditAction.MERCHANT_USER_CREDENTIALS_RESENT, merchantId, linkId, actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, account.getId()));
        return toResponse(merchantId, link);
    }

    private Person findOrCreatePerson(final MerchantUserCreateRequest request, final String email) {
        String phone = TextValues.trimOrNull(request.getPhoneNumber());
        Optional<Person> byEmail = personRepository.findFirstByEmailAndDeletedFalse(email);
        Optional<Person> byPhone = phone == null ? Optional.empty() : personRepository.findFirstByPhoneNumberAndDeletedFalse(phone);
        if (byPhone.isPresent() && (byEmail.isEmpty() || !byEmail.get().getId().equals(byPhone.get().getId()))) {
            throw ValidationException.field("phoneNumber", "Phone number belongs to another person.");
        }
        return byEmail.orElseGet(() -> personRepository.saveAndFlush(merchantUserMapper.toNewPerson(request, email)));
    }

    /** Reuses the person's merchant account, or creates one whose username is the email. */
    private UserAccount findOrCreateAccount(final long merchantId, final Person person, final String email) {
        Optional<UserAccount> existing = userAccountRepository.findByUserTypeAndPersonId(MerchantCodes.MERCHANT_ROLE, person.getId());
        if (existing.isPresent()) {
            requireNotAlreadyMember(merchantId, existing.get());
            return existing.get();
        }
        if (userAccountRepository.findByUsername(email).isPresent()) {
            throw ValidationException.duplicate("email", "Username is already used.");
        }
        return createAccount(person, email);
    }

    private void requireNotAlreadyMember(final long merchantId, final UserAccount account) {
        if (organisationUserRepository.findByOrganisationIdAndUserAccountIdAndDeletedFalse(merchantId, account.getId()).isPresent()) {
            throw ValidationException.duplicate("email", "This user already belongs to this merchant.");
        }
    }

    private UserAccount createAccount(final Person person, final String email) {
        String password = RandomTokens.password(INITIAL_PASSWORD_LENGTH);
        UserAccount saved = userAccountRepository.saveAndFlush(
                merchantUserMapper.toNewUserAccount(person.getId(), email, passwordEncoder.encode(password), DbTime.now(clock)));
        credentialsNotifier.sendCredentials(saved.getId(), email, password, email, person.getPhoneNumber());
        return saved;
    }

    private OrganisationUser createLink(final long merchantId, final UserAccount account, final String jobTitle) {
        return organisationUserRepository.saveAndFlush(
                merchantUserMapper.toNewOrganisationUser(merchantId, account.getId(), jobTitle, DbTime.now(clock)));
    }

    /** The requested roles: distinct, each a merchant user role, each provisioned in {@code role}. */
    private List<Role> resolveRoles(final List<String> codes) {
        boolean distinct = codes != null && new HashSet<>(codes).size() == codes.size();
        if (codes == null || codes.isEmpty() || !distinct || !MerchantAccessCodes.MERCHANT_USER_ROLES.containsAll(codes)) {
            throw ValidationException.field("roles", "Choose one or more distinct merchant roles.");
        }
        List<Role> roles = roleRepository.findByCodeInAndDeletedFalse(codes);
        if (roles.size() != codes.size()) {
            throw ValidationException.field("roles", "A merchant role is not configured.");
        }
        return roles;
    }

    /** Soft-deletes the user's current roles at this merchant and adds one assignment per new role. */
    private void replaceRoles(final long merchantId, final long userAccountId, final List<Role> roles) {
        roleAssignmentRepository.findByUserAccountIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(userAccountId, merchantId)
                .forEach(assignment -> assignment.setDeleted(true));
        roles.forEach(role -> roleAssignmentRepository.save(merchantUserMapper.toNewRoleAssignment(merchantId, userAccountId, role)));
    }

    private List<RoleOptionResponse> roleOptions() {
        return roleRepository.findByCodeInAndDeletedFalse(List.copyOf(MerchantAccessCodes.MERCHANT_USER_ROLES)).stream()
                .map(merchantUserMapper::toRoleOptionResponse)
                .sorted(Comparator.comparing(RoleOptionResponse::code))
                .toList();
    }

    private MerchantUserResponse toResponse(final long merchantId, final OrganisationUser link) {
        return toResponse(merchantId, link, beneficialOwnerPersonIds(merchantId), createdBy(link));
    }

    private MerchantUserResponse toResponse(final long merchantId, final OrganisationUser link, final Set<Long> ownerPersonIds,
                                            final MerchantUserResponse.CreatedBy createdBy) {
        UserAccount account = requireAccount(link.getUserAccountId());
        Person person = personRepository.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new NotFoundException("Person not found."));
        List<RoleAssignment> assignments = roleAssignmentRepository
                .findByUserAccountIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(account.getId(), merchantId);
        List<String> roleCodes = assignments.stream().map(assignment -> assignment.getRole().getCode()).sorted().toList();
        List<String> permissionCodes = assignments.stream()
                .flatMap(assignment -> assignment.getRole().getPermissions().stream())
                .map(Permission::getCode).distinct().sorted().toList();
        return merchantUserMapper.toUserResponse(link, account, person, roleCodes, permissionCodes,
                ownerPersonIds.contains(person.getId()),
                signInLockout.isLocked(account.getId(), account.getUsername()), createdBy);
    }

    /** Organisation user link id -> who created it, in three queries for the whole list. */
    private Map<Long, MerchantUserResponse.CreatedBy> creators(final List<Long> linkIds) {
        Map<Long, MerchantUserResponse.CreatedBy> creators = new HashMap<>();
        if (linkIds.isEmpty()) {
            return creators;
        }
        Map<Long, AuditLog> created = new HashMap<>();
        auditLogs.findByEntityTypeAndEntityIdInAndActionOrderByCreatedAtAscIdAsc(
                        AuditEntityType.ORGANISATION_USER, linkIds, AuditAction.MERCHANT_USER_CREATED.name())
                .forEach(row -> created.putIfAbsent(row.getEntityId(), row));
        Map<Long, UserAccount> actors = userAccountRepository.findAllById(created.values().stream()
                        .map(AuditLog::getUserAccountId).filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        Map<Long, Person> actorPeople = personRepository.findAllById(actors.values().stream()
                        .map(UserAccount::getPersonId).filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(Person::getId, Function.identity()));
        created.forEach((linkId, row) -> {
            UserAccount actor = actors.get(row.getUserAccountId());
            Person person = actor == null ? null : actorPeople.get(actor.getPersonId());
            if (person != null) {
                creators.put(linkId, new MerchantUserResponse.CreatedBy(actor.getId(),
                        person.getFirstName() + " " + person.getLastName(), row.getCreatedAt()));
            }
        });
        return creators;
    }

    private MerchantUserResponse.CreatedBy createdBy(final OrganisationUser link) {
        return auditLogs.findFirstByEntityTypeAndEntityIdAndActionOrderByCreatedAtAscIdAsc(
                        AuditEntityType.ORGANISATION_USER, link.getId(), AuditAction.MERCHANT_USER_CREATED.name())
                .flatMap(audit -> Optional.ofNullable(audit.getUserAccountId())
                        .flatMap(userAccountRepository::findById)
                        .flatMap(account -> personRepository.findByIdAndDeletedFalse(account.getPersonId())
                                .map(person -> new MerchantUserResponse.CreatedBy(account.getId(),
                                        person.getFirstName() + " " + person.getLastName(), audit.getCreatedAt()))))
                .orElse(null);
    }

    private static void requireCurrentVersion(final OrganisationUser link, final java.time.Instant expected) {
        if (expected == null || !expected.equals(link.getUpdatedAt())) {
            throw new ConflictException("This user changed since you loaded it. Refresh and try again.");
        }
    }

    private Set<Long> beneficialOwnerPersonIds(final long merchantId) {
        return organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(merchantId).stream()
                .filter(link -> MerchantReferenceCodes.BENEFICIAL_OWNER.equals(link.getRelationship()))
                .map(link -> link.getPerson().getId())
                .collect(Collectors.toSet());
    }

    private UserAccount requireAccount(final long userAccountId) {
        return userAccountRepository.findById(userAccountId).orElseThrow(() -> new NotFoundException(USER_NOT_FOUND));
    }

    private OrganisationUser requireLink(final long merchantId, final long linkId) {
        merchantLookup.require(merchantId);
        return organisationUserRepository.findByIdAndOrganisationIdAndDeletedFalse(linkId, merchantId)
                .orElseThrow(() -> new NotFoundException("Merchant user not found."));
    }

    private void markUpdatedAndSave(final OrganisationUser link) {
        java.time.Instant now = DbTime.now(clock);
        link.setUpdatedAt(link.getUpdatedAt() != null && !now.isAfter(link.getUpdatedAt())
                ? link.getUpdatedAt().plusSeconds(1) : now);
        organisationUserRepository.save(link);
    }

    private void recordAudit(final AuditAction action, final long merchantId, final long linkId, final AccessSession actor,
                             final Map<String, Object> values) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(action)
                .entityType(AuditEntityType.ORGANISATION_USER)
                .entityId(linkId)
                .organisationId(merchantId)
                .newValues(values)
                .build());
    }
}
