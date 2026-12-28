package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.MerchantUserAccess;
import com.stride.identity.platform.reference.MerchantUserStatus;
import com.stride.identity.merchant.model.MerchantUserRecord;
import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import com.stride.identity.merchant.dto.MerchantUserListFilter;
import com.stride.identity.merchant.dto.MerchantUserListResponse;
import com.stride.identity.merchant.dto.MerchantUserResponse;
import com.stride.identity.merchant.dto.MerchantUserStatusRequest;
import com.stride.identity.merchant.dto.MerchantUserUpdateRequest;
import com.stride.identity.merchant.dto.RoleOptionResponse;
import com.stride.identity.merchant.mapper.MerchantUserMapper;
import com.stride.identity.merchant.model.MerchantAccessCodes;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.merchant.model.MerchantReferenceCodes;
import com.stride.identity.merchant.model.StatusAction;
import com.stride.identity.merchant.repository.MerchantUserSpecifications;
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
import com.stride.identity.platform.account.UserChannelAccessRequest;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditCreations;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditFields;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.person.PersonService;
import com.stride.identity.platform.reference.ChannelAccessStatus;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.dto.StatusCount;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.util.RowVersions;
import com.stride.identity.shared.util.TextNormaliser;
import com.stride.identity.shared.validation.ReasonValidator;
import java.time.Clock;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A merchant's own portal users (ONB-09). A "merchant user" is an {@code organisation_user} link
 * between the merchant and a {@code user_account}; one person may belong to several merchants.
 * Access changes end the user's sessions and are audited in the same transaction.
 */
@Service
@RequiredArgsConstructor
public class MerchantUserService {

    private static final String USER_NOT_FOUND = "User not found.";
    private static final String PERSON_NOT_FOUND = "Person not found.";
    private static final String STALE_USER = "This user changed since you loaded it. Refresh and try again.";
    /** Long enough to clear {@code PasswordChangeService}'s minimum with margin. */
    private static final int INITIAL_PASSWORD_LENGTH = 16;

    private final MerchantLookup merchantLookup;
    private final PersonRepository personRepository;
    private final PersonService personService;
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
    private final AuditCreations auditCreations;
    private final AccountDirectory accountDirectory;
    private final UserChannelAccessRepository userChannelAccessRepository;

    @Transactional(readOnly = true)
    public MerchantUserListResponse list(long merchantId) {
        return list(merchantId, MerchantUserListFilter.builder().build());
    }

    /**
     * One page of the merchant's users, filtered and sorted in SQL, with totals by membership
     * status over all of them. Ownership and creators are loaded once for the page, not per user.
     */
    @Transactional(readOnly = true)
    public MerchantUserListResponse list(long merchantId, MerchantUserListFilter filter) {
        merchantLookup.require(merchantId);
        filter.validate();
        Page<OrganisationUser> page = organisationUserRepository.findAll(
                MerchantUserSpecifications.forMerchant(merchantId, filter), filter.pageable(Sort.by("createdAt").ascending()));
        return MerchantUserListResponse.builder()
                .items(toResponses(merchantId, page.getContent()))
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
    public MerchantUserResponse create(long merchantId, MerchantUserCreateRequest request, AccessSession actor) {
        merchantLookup.require(merchantId);
        List<Role> roles = resolveRoles(request.getRoles());
        Person person = personService.findOrCreateAccountHolder(merchantUserMapper.toNewPersonDetails(request));
        UserAccount account = findOrCreateAccount(merchantId, person);
        OrganisationUser link = createLink(merchantId, account, request.getJobTitle());
        replaceRoles(merchantId, account.getId(), roles);
        recordAudit(AuditAction.MERCHANT_USER_CREATED, link, actor, null,
                Map.of(AuditFields.USER_ACCOUNT_ID, account.getId(), AuditFields.STATUS, MerchantUserStatus.ACTIVE.name(),
                        AuditFields.ROLES, roles.stream().map(Role::getCode).sorted().toList()));
        return toResponse(merchantId, link);
    }

    @Transactional
    public MerchantUserResponse update(long merchantId, long linkId, MerchantUserUpdateRequest request, AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        RowVersions.requireCurrent(link.getUpdatedAt(), request.updatedAt(), STALE_USER);
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        if (request.roles() != null) {
            List<Role> roles = resolveRoles(request.roles());
            before.put(AuditFields.ROLES, roleCodes(currentRoles(merchantId, link.getUserAccountId())));
            replaceRoles(merchantId, link.getUserAccountId(), roles);
            after.put(AuditFields.ROLES, roles.stream().map(Role::getCode).sorted().toList());
            accountSessions.endAllSessions(link.getUserAccountId());
        }
        if (request.jobTitle() != null) {
            before.put(AuditFields.JOB_TITLE, link.getJobTitle());
            link.setJobTitle(TextNormaliser.trimOrNull(request.jobTitle()));
            after.put(AuditFields.JOB_TITLE, link.getJobTitle());
        }
        markUpdatedAndSave(link);
        after.put(AuditFields.USER_ACCOUNT_ID, link.getUserAccountId());
        AuditAction action = request.roles() != null ? AuditAction.MERCHANT_USER_ROLES_CHANGED : AuditAction.MERCHANT_USER_UPDATED;
        recordAudit(action, link, actor, before, after);
        return toResponse(merchantId, link);
    }

    @Transactional
    public MerchantUserResponse changeStatus(long merchantId, long linkId, MerchantUserStatusRequest request, AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        RowVersions.requireCurrent(link.getUpdatedAt(), request.updatedAt(), STALE_USER);
        StatusAction action = StatusAction.parse(request.action(), StatusAction.SUSPEND, StatusAction.REACTIVATE);
        String reason = ReasonValidator.requireReason("reason", request.reason());
        if (action == StatusAction.SUSPEND && link.getStatus() == MerchantUserStatus.SUSPENDED) {
            throw ValidationException.field("action", "This user is already suspended.");
        }
        if (action == StatusAction.REACTIVATE && link.getStatus() != MerchantUserStatus.SUSPENDED) {
            throw ValidationException.field("action", "Only a suspended user can be reactivated.");
        }

        String previous = link.getStatus().name();
        link.setStatus(action == StatusAction.SUSPEND ? MerchantUserStatus.SUSPENDED : MerchantUserStatus.ACTIVE);
        link.setStatusDescription(action == StatusAction.SUSPEND ? reason : null);
        markUpdatedAndSave(link);
        accountSessions.endAllSessions(link.getUserAccountId());
        AuditAction auditAction = action == StatusAction.SUSPEND ? AuditAction.MERCHANT_USER_SUSPENDED : AuditAction.MERCHANT_USER_REACTIVATED;
        recordAudit(auditAction, link, actor, Map.of(AuditFields.STATUS, previous), Map.of(AuditFields.STATUS, link.getStatus().name(), AuditFields.REASON, reason));
        return toResponse(merchantId, link);
    }

    /** Removes the user from this merchant only; their account and other merchants are untouched. */
    @Transactional
    public void remove(long merchantId, long linkId, AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        link.setDeleted(true);
        markUpdatedAndSave(link);
        removeCurrentRoles(merchantId, link.getUserAccountId());
        accountSessions.endAllSessions(link.getUserAccountId());
        recordAudit(AuditAction.MERCHANT_USER_REMOVED, link, actor, null, Map.of(AuditFields.USER_ACCOUNT_ID, link.getUserAccountId()));
    }

    /**
     * Makes the user change their password at next sign-in and ends their sessions.
     *
     * @param mayChangeSharedAccount whether the caller may change an account that also belongs to
     *        other merchants (back-office users with {@code backoffice.merchant.edit})
     */
    @Transactional
    public MerchantUserResponse requirePasswordChange(long merchantId, long linkId, AccessSession actor, boolean mayChangeSharedAccount) {
        OrganisationUser link = requireLink(merchantId, linkId);
        UserAccount account = requireAccountChangeableHere(link, mayChangeSharedAccount);
        account.setPasswordChangeRequired(true);
        account.setUpdatedAt(RowVersions.nextUpdatedAt(account.getUpdatedAt(), clock));
        userAccountRepository.save(account);
        accountSessions.endAllSessions(account.getId());
        recordAudit(AuditAction.MERCHANT_USER_PASSWORD_CHANGE_REQUIRED, link, actor, null, Map.of(AuditFields.USER_ACCOUNT_ID, account.getId()));
        return toResponse(merchantId, link);
    }

    /**
     * Clears a sign-in lockout caused by too many wrong passwords.
     *
     * @param mayChangeSharedAccount as for {@link #requirePasswordChange}
     */
    @Transactional
    public MerchantUserResponse unlock(long merchantId, long linkId, AccessSession actor, boolean mayChangeSharedAccount) {
        OrganisationUser link = requireLink(merchantId, linkId);
        UserAccount account = requireAccountChangeableHere(link, mayChangeSharedAccount);
        accountSessions.clearSignInLockout(account.getId());
        recordAudit(AuditAction.MERCHANT_USER_UNLOCKED, link, actor, null, Map.of(AuditFields.USER_ACCOUNT_ID, account.getId()));
        return toResponse(merchantId, link);
    }

    /**
     * Regenerates this merchant user's password and re-delivers it; the old password stops working at once.
     *
     * @param mayChangeSharedAccount as for {@link #requirePasswordChange}
     */
    @Transactional
    public MerchantUserResponse resendCredentials(long merchantId, long linkId, AccessSession actor, boolean mayChangeSharedAccount) {
        OrganisationUser link = requireLink(merchantId, linkId);
        if (link.getStatus() != MerchantUserStatus.ACTIVE) {
            throw ValidationException.field("status", "Reactivate the merchant user before resending credentials.");
        }
        UserAccount account = requireAccountChangeableHere(link, mayChangeSharedAccount);
        Person person = personRepository.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new NotFoundException(PERSON_NOT_FOUND));
        String password = RandomTokens.password(INITIAL_PASSWORD_LENGTH);
        account.setPasswordHash(passwordEncoder.encode(password));
        account.setPasswordChangeRequired(true);
        account.setUpdatedAt(RowVersions.nextUpdatedAt(account.getUpdatedAt(), clock));
        userAccountRepository.save(account);
        accountSessions.endAllSessions(account.getId());
        credentialsNotifier.sendCredentials(account.getId(), account.getUsername(), password, person.getEmail(), person.getPhoneNumber());
        recordAudit(AuditAction.MERCHANT_USER_CREDENTIALS_RESENT, link, actor, null, Map.of(AuditFields.USER_ACCOUNT_ID, account.getId()));
        return toResponse(merchantId, link);
    }

    /**
     * Grants or blocks this merchant user's {@code MERCHANT_PORTAL} sign-in access and ends their sessions.
     *
     * @param mayChangeSharedAccount as for {@link #requirePasswordChange}
     */
    @Transactional
    public MerchantUserResponse setPortalAccess(long merchantId, long linkId, UserChannelAccessRequest request,
            AccessSession actor, boolean mayChangeSharedAccount) {
        OrganisationUser link = requireLink(merchantId, linkId);
        if (!AccountCodes.MERCHANT_PORTAL_CHANNEL.equals(request.getChannel())) {
            throw ValidationException.field("channel", "Use MERCHANT_PORTAL.");
        }
        UserAccount account = requireAccountChangeableHere(link, mayChangeSharedAccount);
        if (actor.isUser() && account.getId().equals(actor.principalId())) {
            throw new ForbiddenException("Ask another admin to change your access.");
        }
        String reason = ReasonValidator.requireReason("reason", request.getReason());
        if (!List.of(ChannelAccessStatus.ACTIVE.name(), ChannelAccessStatus.BLOCKED.name()).contains(request.getStatus())) {
            throw ValidationException.field("status", "Use ACTIVE or BLOCKED.");
        }
        ChannelAccessStatus status = ChannelAccessStatus.valueOf(request.getStatus());
        UserChannelAccess access = userChannelAccessRepository
                .findByUserAccountIdAndChannel(account.getId(), AccountCodes.MERCHANT_PORTAL_CHANNEL)
                .orElseGet(UserChannelAccess::new);
        access.setUserAccountId(account.getId());
        access.setChannel(AccountCodes.MERCHANT_PORTAL_CHANNEL);
        access.setStatus(status);
        access.setStatusDescription(reason);
        access.setUpdatedAt(DbTime.now(clock));
        userChannelAccessRepository.save(access);
        accountSessions.endAllSessions(account.getId());
        recordAudit(AuditAction.MERCHANT_USER_PORTAL_ACCESS_CHANGED, link, actor, null,
                Map.of(AuditFields.USER_ACCOUNT_ID, account.getId(), AuditFields.STATUS, request.getStatus(), AuditFields.REASON, reason));
        return toResponse(merchantId, link);
    }

    /**
     * The link's account, when this caller may change its sign-in state. An account that also
     * belongs to other merchants is changed only by back-office users with {@code backoffice.merchant.edit}: a merchant's own admin must
     * not reset or lock out a person's access to another merchant.
     */
    private UserAccount requireAccountChangeableHere(OrganisationUser link, boolean mayChangeSharedAccount) {
        UserAccount account = requireAccount(link.getUserAccountId());
        if (!mayChangeSharedAccount && organisationUserRepository.countByUserAccountIdAndDeletedFalse(account.getId()) > 1) {
            throw new ForbiddenException("This user also belongs to other merchants. Ask Stride support to change their sign-in.");
        }
        return account;
    }

    /** Reuses the person's merchant account, or creates one whose username is the email. */
    private UserAccount findOrCreateAccount(long merchantId, Person person) {
        Optional<UserAccount> existing = userAccountRepository.findByUserTypeAndPersonId(MerchantCodes.MERCHANT_ROLE, person.getId());
        if (existing.isPresent()) {
            requireNotAlreadyMember(merchantId, existing.get());
            return existing.get();
        }
        if (userAccountRepository.findByUsername(person.getEmail()).isPresent()) {
            throw ValidationException.duplicate("email", "Username is already used.");
        }
        return createAccount(person);
    }

    private void requireNotAlreadyMember(long merchantId, UserAccount account) {
        if (organisationUserRepository.findByOrganisationIdAndUserAccountIdAndDeletedFalse(merchantId, account.getId()).isPresent()) {
            throw ValidationException.duplicate("email", "This user already belongs to this merchant.");
        }
    }

    private UserAccount createAccount(Person person) {
        String email = person.getEmail();
        String password = RandomTokens.password(INITIAL_PASSWORD_LENGTH);
        UserAccount saved = userAccountRepository.saveAndFlush(merchantUserMapper.toNewUserAccount(person.getId(), email, passwordEncoder.encode(password), DbTime.now(clock)));
        credentialsNotifier.sendCredentials(saved.getId(), email, password, email, person.getPhoneNumber());
        return saved;
    }

    private OrganisationUser createLink(long merchantId, UserAccount account, String jobTitle) {
        return organisationUserRepository.saveAndFlush(merchantUserMapper.toNewOrganisationUser(merchantId, account.getId(), jobTitle, DbTime.now(clock)));
    }

    /** The requested roles: distinct, each a merchant user role, each provisioned in {@code role}. */
    private List<Role> resolveRoles(List<String> codes) {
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

    private List<RoleAssignment> currentRoles(long merchantId, long userAccountId) {
        return roleAssignmentRepository.findActiveByUserAccountIdAndOrganisationId(userAccountId, merchantId);
    }

    private void removeCurrentRoles(long merchantId, long userAccountId) {
        currentRoles(merchantId, userAccountId).forEach(assignment -> {
            assignment.setDeleted(true);
            assignment.setUpdatedAt(DbTime.now(clock));
        });
    }

    /** Soft-deletes the user's current roles at this merchant and adds one assignment per new role. */
    private void replaceRoles(long merchantId, long userAccountId, List<Role> roles) {
        removeCurrentRoles(merchantId, userAccountId);
        roles.forEach(role -> roleAssignmentRepository.save(merchantUserMapper.toNewRoleAssignment(merchantId, userAccountId, role)));
    }

    private List<RoleOptionResponse> roleOptions() {
        return roleRepository.findByCodeInAndDeletedFalse(List.copyOf(MerchantAccessCodes.MERCHANT_USER_ROLES)).stream()
                .map(RoleOptionResponse::of)
                .sorted(Comparator.comparing(RoleOptionResponse::code))
                .toList();
    }

    private MerchantUserResponse toResponse(long merchantId, OrganisationUser link) {
        return toResponses(merchantId, List.of(link)).getFirst();
    }

    /**
     * Responses for a page of links in a fixed number of queries (accounts, people, roles,
     * owners, creators), plus one lockout read per account.
     */
    private List<MerchantUserResponse> toResponses(long merchantId, List<OrganisationUser> links) {
        if (links.isEmpty()) {
            return List.of();
        }
        List<Long> accountIds = links.stream().map(OrganisationUser::getUserAccountId).distinct().toList();
        Map<Long, UserAccount> accounts = userAccountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        Map<Long, Person> people = personRepository.findAllById(accounts.values().stream().map(UserAccount::getPersonId).distinct().toList())
                .stream().filter(person -> !person.isDeleted())
                .collect(Collectors.toMap(Person::getId, Function.identity()));
        Map<Long, List<RoleAssignment>> rolesByAccount = roleAssignmentRepository
                .findActiveByUserAccountIdInAndOrganisationId(accountIds, merchantId).stream()
                .collect(Collectors.groupingBy(RoleAssignment::getUserAccountId));
        Map<Long, UserChannelAccess> portalAccessByAccount = userChannelAccessRepository
                .findByUserAccountIdIn(accountIds).stream()
                .filter(access -> AccountCodes.MERCHANT_PORTAL_CHANNEL.equals(access.getChannel()))
                .collect(Collectors.toMap(UserChannelAccess::getUserAccountId, Function.identity()));
        Set<Long> ownerPersonIds = beneficialOwnerPersonIds(merchantId);
        Map<Long, MerchantUserResponse.CreatedBy> creators = creators(links.stream().map(OrganisationUser::getId).toList());
        return links.stream().map(link -> {
            UserAccount account = accounts.get(link.getUserAccountId());
            if (account == null) {
                throw new NotFoundException(USER_NOT_FOUND);
            }
            Person person = people.get(account.getPersonId());
            if (person == null) {
                throw new NotFoundException(PERSON_NOT_FOUND);
            }
            List<RoleAssignment> assignments = rolesByAccount.getOrDefault(account.getId(), List.of());
            UserChannelAccess portalAccess = portalAccessByAccount.get(account.getId());
            MerchantUserAccess access = MerchantUserAccess.builder()
                    .roleCodes(roleCodes(assignments))
                    .permissionCodes(permissionCodes(assignments))
                    .locked(signInLockout.isLocked(account.getId()))
                    .portalAccessStatus(portalAccess == null ? null : portalAccess.getStatus().name())
                    .portalAccessStatusDescription(portalAccess == null ? null : portalAccess.getStatusDescription())
                    .build();
            return merchantUserMapper.toUserResponse(new MerchantUserRecord(link, account, person), access, ownerPersonIds.contains(person.getId()), creators.get(link.getId()));
        }).toList();
    }

    private static List<String> roleCodes(List<RoleAssignment> assignments) {
        return assignments.stream().map(assignment -> assignment.getRole().getCode()).sorted().toList();
    }

    private static List<String> permissionCodes(List<RoleAssignment> assignments) {
        return assignments.stream()
                .flatMap(assignment -> assignment.getRole().permissionCodes().stream())
                .distinct().sorted().toList();
    }

    /** Organisation user link id -> who created it, in three queries for the whole page. */
    private Map<Long, MerchantUserResponse.CreatedBy> creators(List<Long> linkIds) {
        Map<Long, AuditLog> created = auditCreations.firstByEntity(AuditEntityType.ORGANISATION_USER, linkIds, AuditAction.MERCHANT_USER_CREATED);
        Map<Long, String> names = accountDirectory.fullNames(created.values().stream().map(AuditLog::getUserAccountId).toList());
        Map<Long, MerchantUserResponse.CreatedBy> creators = new HashMap<>();
        created.forEach((linkId, row) -> {
            String name = names.get(row.getUserAccountId());
            if (name != null) {
                creators.put(linkId, new MerchantUserResponse.CreatedBy(row.getUserAccountId(), name, row.getCreatedAt()));
            }
        });
        return creators;
    }

    private Set<Long> beneficialOwnerPersonIds(long merchantId) {
        return organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(merchantId).stream()
                .filter(link -> MerchantReferenceCodes.BENEFICIAL_OWNER.equals(link.getRelationship()))
                .map(link -> link.getPerson().getId())
                .collect(Collectors.toSet());
    }

    private UserAccount requireAccount(long userAccountId) {
        return userAccountRepository.findById(userAccountId).orElseThrow(() -> new NotFoundException(USER_NOT_FOUND));
    }

    private OrganisationUser requireLink(long merchantId, long linkId) {
        merchantLookup.require(merchantId);
        return organisationUserRepository.findByIdAndOrganisationIdAndDeletedFalse(linkId, merchantId)
                .orElseThrow(() -> new NotFoundException("Merchant user not found."));
    }

    private void markUpdatedAndSave(OrganisationUser link) {
        link.setUpdatedAt(RowVersions.nextUpdatedAt(link.getUpdatedAt(), clock));
        organisationUserRepository.save(link);
    }

    private void recordAudit(AuditAction action, OrganisationUser link, AccessSession actor, Map<String, Object> oldValues, Map<String, Object> newValues) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(action)
                .entityType(AuditEntityType.ORGANISATION_USER)
                .entityId(link.getId())
                .organisationId(link.getOrganisationId())
                .oldValues(oldValues)
                .newValues(newValues)
                .build());
    }
}
