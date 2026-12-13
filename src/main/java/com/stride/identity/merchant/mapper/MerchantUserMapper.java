package com.stride.identity.merchant.mapper;

import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import com.stride.identity.merchant.dto.MerchantUserResponse;
import com.stride.identity.merchant.dto.RoleOptionResponse;

import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.shared.util.TextValues;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Converts merchant user records: a create request into new {@code person}, {@code user_account},
 * {@code organisation_user} and {@code role_assignment} rows, and those rows into the response DTO.
 * Pure conversion: no repository calls, no business rules.
 */
@Component
public class MerchantUserMapper {

    /** @param email already trimmed and in lower case */
    public Person toNewPerson(final MerchantUserCreateRequest request, final String email) {
        Person person = new Person();
        person.setFirstName(request.getFirstName().trim());
        person.setMiddleName(TextValues.trimOrNull(request.getMiddleName()));
        person.setLastName(request.getLastName().trim());
        person.setEmail(email);
        person.setPhoneNumber(TextValues.trimOrNull(request.getPhoneNumber()));
        return person;
    }

    /** An active merchant account carrying its generated initial password; it must be changed at first sign-in. */
    public UserAccount toNewUserAccount(final long personId, final String username, final String passwordHash,
                                        final Instant createdAt) {
        UserAccount account = new UserAccount();
        account.setUserType(MerchantCodes.MERCHANT_ROLE);
        account.setPersonId(personId);
        account.setUsername(username);
        account.setPasswordHash(passwordHash);
        account.setPasswordChangeRequired(true);
        account.setStatus(StatusCodes.ACTIVE);
        account.setCreatedAt(createdAt);
        account.setUpdatedAt(createdAt);
        return account;
    }

    /** The link that makes an account a user of one merchant. */
    public OrganisationUser toNewOrganisationUser(final long merchantId, final long userAccountId, final String jobTitle,
                                                  final Instant now) {
        OrganisationUser link = new OrganisationUser();
        link.setOrganisationId(merchantId);
        link.setUserAccountId(userAccountId);
        link.setJobTitle(TextValues.trimOrNull(jobTitle));
        link.setStatus(StatusCodes.ACTIVE);
        link.setCreatedAt(now);
        link.setUpdatedAt(now);
        return link;
    }

    /** A role assignment giving the user one role at one merchant. */
    public RoleAssignment toNewRoleAssignment(final long merchantId, final long userAccountId, final Role role) {
        RoleAssignment assignment = new RoleAssignment();
        assignment.setUserAccountId(userAccountId);
        assignment.setOrganisationId(merchantId);
        assignment.setRole(role);
        return assignment;
    }

    /**
     * @param roleCodes        the user's role codes at this merchant
     * @param beneficialOwner  whether the person is linked to the merchant as a beneficial owner
     */
    public MerchantUserResponse toUserResponse(final OrganisationUser link, final UserAccount account, final Person person,
                                               final List<String> roleCodes, final List<String> permissionCodes,
                                               final boolean beneficialOwner, final boolean locked,
                                               final MerchantUserResponse.CreatedBy createdBy) {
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
                .status(link.getStatus())
                .statusDescription(link.getStatusDescription())
                .accountStatus(account.getStatus())
                .accountStatusDescription(account.getStatusDescription())
                .locked(locked)
                .passwordChangeRequired(account.isPasswordChangeRequired())
                .owner(beneficialOwner)
                .createdBy(createdBy)
                .roles(roleCodes)
                .permissions(permissionCodes)
                .createdAt(link.getCreatedAt())
                .updatedAt(link.getUpdatedAt())
                .build();
    }

    public RoleOptionResponse toRoleOptionResponse(final Role role) {
        return new RoleOptionResponse(role.getCode(), role.getName(), role.getDescription());
    }
}
