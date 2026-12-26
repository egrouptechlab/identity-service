package com.stride.identity.merchant.mapper;

import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import com.stride.identity.platform.reference.MerchantUserStatus;
import com.stride.identity.platform.reference.AccountStatus;
import com.stride.identity.merchant.dto.MerchantUserResponse;

import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.merchant.model.MerchantUserAccess;
import com.stride.identity.merchant.model.MerchantUserRecord;
import com.stride.identity.platform.person.NewPerson;
import com.stride.identity.platform.person.Person;
import com.stride.identity.shared.util.TextNormaliser;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Converts merchant user records: a create request into person details and new {@code user_account},
 * {@code organisation_user} and {@code role_assignment} rows, and those rows into the response DTO.
 * Pure conversion: no repository calls, no business rules.
 */
@Component
public class MerchantUserMapper {

    /** The person details of a new merchant user, as entered; {@code PersonService} cleans them. */
    public NewPerson toNewPersonDetails(MerchantUserCreateRequest request) {
        return NewPerson.builder()
                .firstName(request.getFirstName())
                .middleName(request.getMiddleName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .phoneNumber(request.getPhoneNumber())
                .build();
    }

    /** An active merchant account carrying its generated initial password; it must be changed at first sign-in. */
    public UserAccount toNewUserAccount(long personId, String username, String passwordHash, Instant createdAt) {
        UserAccount account = new UserAccount();
        account.setUserType(MerchantCodes.MERCHANT_ROLE);
        account.setPersonId(personId);
        account.setUsername(username);
        account.setPasswordHash(passwordHash);
        account.setPasswordChangeRequired(true);
        account.setStatus(AccountStatus.ACTIVE);
        account.setCreatedAt(createdAt);
        account.setUpdatedAt(createdAt);
        return account;
    }

    /** The link that makes an account a user of one merchant. */
    public OrganisationUser toNewOrganisationUser(long merchantId, long userAccountId, String jobTitle, Instant now) {
        OrganisationUser link = new OrganisationUser();
        link.setOrganisationId(merchantId);
        link.setUserAccountId(userAccountId);
        link.setJobTitle(TextNormaliser.trimOrNull(jobTitle));
        link.setStatus(MerchantUserStatus.ACTIVE);
        link.setCreatedAt(now);
        link.setUpdatedAt(now);
        return link;
    }

    /** A role assignment giving the user one role at one merchant. */
    public RoleAssignment toNewRoleAssignment(long merchantId, long userAccountId, Role role) {
        RoleAssignment assignment = new RoleAssignment();
        assignment.setUserAccountId(userAccountId);
        assignment.setOrganisationId(merchantId);
        assignment.setRole(role);
        return assignment;
    }

    /** @param beneficialOwner whether the person is linked to the merchant as a beneficial owner */
    public MerchantUserResponse toUserResponse(MerchantUserRecord user, MerchantUserAccess access, boolean beneficialOwner, MerchantUserResponse.CreatedBy createdBy) {
        OrganisationUser link = user.getLink();
        UserAccount account = user.getAccount();
        Person person = user.getPerson();
        return MerchantUserResponse.builder()
                .id(link.getId())
                .userAccountId(account.getId())
                .personId(person.getId())
                .username(account.getUsername())
                .firstName(person.getFirstName())
                .middleName(person.getMiddleName())
                .lastName(person.getLastName())
                .email(person.getEmail())
                .phoneNumber(person.getPhoneNumber())
                .jobTitle(link.getJobTitle())
                .status(link.getStatus().name())
                .statusDescription(link.getStatusDescription())
                .accountStatus(account.getStatus().name())
                .accountStatusDescription(account.getStatusDescription())
                .locked(access.isLocked())
                .portalAccessStatus(access.getPortalAccessStatus())
                .portalAccessStatusDescription(access.getPortalAccessStatusDescription())
                .passwordChangeRequired(account.isPasswordChangeRequired())
                .owner(beneficialOwner)
                .createdBy(createdBy)
                .roles(access.getRoleCodes())
                .permissions(access.getPermissionCodes())
                .createdAt(link.getCreatedAt())
                .updatedAt(link.getUpdatedAt())
                .build();
    }
}
