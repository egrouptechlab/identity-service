package com.stride.onboarding.auth.service;

import com.stride.onboarding.auth.dto.MerchantUserDtos.Create;
import com.stride.onboarding.auth.dto.MerchantUserDtos.Item;
import com.stride.onboarding.auth.dto.MerchantUserDtos.ListResponse;
import com.stride.onboarding.auth.dto.MerchantUserDtos.RoleOption;
import com.stride.onboarding.auth.dto.MerchantUserDtos.Status;
import com.stride.onboarding.auth.dto.MerchantUserDtos.Update;
import com.stride.onboarding.auth.mapper.MerchantUserMapper;
import com.stride.onboarding.auth.model.AuthCodes;
import com.stride.onboarding.auth.model.OrganisationUser;
import com.stride.onboarding.auth.model.Role;
import com.stride.onboarding.auth.model.StatusAction;
import com.stride.onboarding.auth.model.UserAccount;
import com.stride.onboarding.auth.repository.OrganisationUserRepository;
import com.stride.onboarding.auth.repository.RoleAssignmentRepository;
import com.stride.onboarding.auth.repository.RoleRepository;
import com.stride.onboarding.auth.repository.UserAccountRepository;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.model.MerchantReferenceCodes;
import com.stride.onboarding.merchant.model.Person;
import com.stride.onboarding.merchant.repository.OrganisationPersonRepository;
import com.stride.onboarding.merchant.repository.PersonRepository;
import com.stride.onboarding.merchant.service.MerchantLookup;
import com.stride.onboarding.shared.audit.AuditAction;
import com.stride.onboarding.shared.audit.AuditEntityType;
import com.stride.onboarding.shared.audit.AuditFields;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.dto.AuditEntry;
import com.stride.onboarding.shared.exception.NotFoundException;
import com.stride.onboarding.shared.exception.ValidationException;
import com.stride.onboarding.shared.model.StatusCodes;
import com.stride.onboarding.shared.util.DbTime;
import com.stride.onboarding.shared.util.RandomTokens;
import com.stride.onboarding.shared.util.TextValues;
import com.stride.onboarding.shared.validation.ReasonValidator;
import java.time.Clock;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A merchant's own portal users (ONB-09). A "merchant user" is an {@code organisation_user} link
 * between the merchant and a {@code user_account}; one person may belong to several merchants.
 * Every access change ends the user's open sessions, so it takes effect at once.
 */
@Service
@RequiredArgsConstructor
public class MerchantUserService {

    private static final int INITIAL_PASSWORD_BYTES = 24;
    private static final String USER_NOT_FOUND = "User not found.";

    private final MerchantLookup merchantLookup;
    private final PersonRepository personRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrganisationUserRepository organisationUserRepository;
    private final OrganisationPersonRepository organisationPersonRepository;
    private final RoleRepository roleRepository;
    private final RoleAssignmentRepository roleAssignmentRepository;
    private final CredentialDelivery credentialDelivery;
    private final AuditWriter auditWriter;
    private final Clock clock;
    private final PasswordEncoder passwordEncoder;
    private final SignInLockout signInLockout;
    private final SessionService sessionService;
    private final MerchantUserMapper merchantUserMapper;

    @Transactional(readOnly = true)
    public ListResponse list(final long merchantId) {
        merchantLookup.require(merchantId);
        List<Item> users = organisationUserRepository.findByOrganisationIdAndDeletedFalseOrderById(merchantId).stream()
                .map(link -> toItem(merchantId, link))
                .toList();
        return new ListResponse(users, roleOptions());
    }

    /**
     * Adds a user to the merchant. An existing person or account (matched by email, then phone) is
     * reused; a new account gets a random initial password, sent by {@link CredentialDelivery}, that
     * must be changed at first sign-in.
     */
    @Transactional
    public Item create(final long merchantId, final Create request, final AccessSession actor) {
        merchantLookup.require(merchantId);
        List<Role> roles = resolveRoles(request.roles());
        String email = TextValues.lowerCaseOrNull(request.email());
        Person person = findOrCreatePerson(request, email);
        UserAccount account = findOrCreateAccount(merchantId, person, email);
        OrganisationUser link = createLink(merchantId, account, request.jobTitle());
        replaceRoles(merchantId, account.getId(), roles);
        recordAudit(AuditAction.MERCHANT_USER_INVITED, merchantId, link.getId(), actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, account.getId(), AuditFields.STATUS, StatusCodes.ACTIVE));
        return toItem(merchantId, link);
    }

    @Transactional
    public Item update(final long merchantId, final long linkId, final Update request, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        if (request.roles() != null) {
            replaceRoles(merchantId, link.getUserAccountId(), resolveRoles(request.roles()));
        }
        if (request.jobTitle() != null) {
            link.setJobTitle(request.jobTitle().trim());
        }
        markUpdatedAndSave(link);
        recordAudit(AuditAction.MERCHANT_USER_ROLES_CHANGED, merchantId, linkId, actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, link.getUserAccountId()));
        return toItem(merchantId, link);
    }

    @Transactional
    public Item changeStatus(final long merchantId, final long linkId, final Status request, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        StatusAction action = StatusAction.parse(request.action(), StatusAction.SUSPEND, StatusAction.REACTIVATE);
        String reason = action.needsReason() ? ReasonValidator.requireReason("reason", request.reason()) : null;

        link.setStatus(action.resultingStatus());
        link.setStatusDescription(reason);
        markUpdatedAndSave(link);
        sessionService.revokeAllSessions(link.getUserAccountId());
        AuditAction auditAction = action == StatusAction.SUSPEND ? AuditAction.MERCHANT_USER_SUSPENDED : AuditAction.MERCHANT_USER_REACTIVATED;
        recordAudit(auditAction, merchantId, linkId, actor, Map.of(AuditFields.STATUS, link.getStatus()));
        return toItem(merchantId, link);
    }

    /** Removes the user from this merchant only; their account and other merchants are untouched. */
    @Transactional
    public void remove(final long merchantId, final long linkId, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        link.setDeleted(true);
        markUpdatedAndSave(link);
        roleAssignmentRepository.findByUserAccountIdAndOrganisationId(link.getUserAccountId(), merchantId)
                .forEach(assignment -> assignment.setDeleted(true));
        sessionService.revokeAllSessions(link.getUserAccountId());
        recordAudit(AuditAction.MERCHANT_USER_REMOVED, merchantId, linkId, actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, link.getUserAccountId()));
    }

    @Transactional
    public Item requirePasswordChange(final long merchantId, final long linkId, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        UserAccount account = requireAccount(link.getUserAccountId());
        account.setPasswordChangeRequired(true);
        userAccountRepository.save(account);
        sessionService.revokeAllSessions(account.getId());
        recordAudit(AuditAction.MERCHANT_USER_PASSWORD_CHANGE_REQUIRED, merchantId, linkId, actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, account.getId()));
        return toItem(merchantId, link);
    }

    /** Clears a sign-in lockout caused by too many wrong passwords. */
    @Transactional
    public Item unlock(final long merchantId, final long linkId, final AccessSession actor) {
        OrganisationUser link = requireLink(merchantId, linkId);
        UserAccount account = requireAccount(link.getUserAccountId());
        signInLockout.unlock(signInLockout.subjectFor(account.getId(), account.getUsername()));
        recordAudit(AuditAction.MERCHANT_USER_UNLOCKED, merchantId, linkId, actor,
                Map.of(AuditFields.USER_ACCOUNT_ID, account.getId()));
        return toItem(merchantId, link);
    }

    private Person findOrCreatePerson(final Create request, final String email) {
        String phone = TextValues.trimOrNull(request.phoneNumber());
        return personRepository.findFirstByEmailAndDeletedFalse(email)
                .or(() -> phone == null ? Optional.empty() : personRepository.findFirstByPhoneNumberAndDeletedFalse(phone))
                .orElseGet(() -> personRepository.saveAndFlush(merchantUserMapper.toNewPerson(request, email)));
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
        String initialPassword = RandomTokens.urlSafe(INITIAL_PASSWORD_BYTES);
        UserAccount saved = userAccountRepository.saveAndFlush(
                merchantUserMapper.toNewUserAccount(person.getId(), email, passwordEncoder.encode(initialPassword)));
        credentialDelivery.deliver(email, email, initialPassword);
        return saved;
    }

    private OrganisationUser createLink(final long merchantId, final UserAccount account, final String jobTitle) {
        return organisationUserRepository.saveAndFlush(
                merchantUserMapper.toNewOrganisationUser(merchantId, account.getId(), jobTitle, DbTime.now(clock)));
    }

    /** The requested roles: distinct, each a merchant user role, each provisioned in {@code role}. */
    private List<Role> resolveRoles(final List<String> codes) {
        boolean distinct = codes != null && new HashSet<>(codes).size() == codes.size();
        if (codes == null || codes.isEmpty() || !distinct || !AuthCodes.MERCHANT_USER_ROLES.containsAll(codes)) {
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
        roleAssignmentRepository.findByUserAccountIdAndOrganisationId(userAccountId, merchantId)
                .forEach(assignment -> assignment.setDeleted(true));
        roles.forEach(role -> roleAssignmentRepository.save(merchantUserMapper.toNewRoleAssignment(merchantId, userAccountId, role)));
    }

    private List<RoleOption> roleOptions() {
        return roleRepository.findByCodeInAndDeletedFalse(List.copyOf(AuthCodes.MERCHANT_USER_ROLES)).stream()
                .map(merchantUserMapper::toRoleOptionDto)
                .sorted(Comparator.comparing(RoleOption::code))
                .toList();
    }

    private Item toItem(final long merchantId, final OrganisationUser link) {
        UserAccount account = requireAccount(link.getUserAccountId());
        Person person = personRepository.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new NotFoundException("Person not found."));
        List<String> roleCodes = roleAssignmentRepository.findByUserAccountIdAndOrganisationId(account.getId(), merchantId).stream()
                .map(assignment -> assignment.getRole().getCode())
                .sorted()
                .toList();
        return merchantUserMapper.toUserItemDto(link, account, person, roleCodes, isBeneficialOwner(merchantId, person.getId()));
    }

    private boolean isBeneficialOwner(final long merchantId, final long personId) {
        return organisationPersonRepository.findActiveForMerchant(merchantId).stream()
                .anyMatch(link -> link.getPerson().getId().equals(personId)
                        && MerchantReferenceCodes.BENEFICIAL_OWNER.equals(link.getRelationship()));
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
        link.setUpdatedAt(DbTime.now(clock));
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
