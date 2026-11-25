package com.stride.onboarding.auth.mapper;

import com.stride.onboarding.auth.dto.MerchantUserDtos;
import com.stride.onboarding.auth.model.OrganisationUser;
import com.stride.onboarding.auth.model.Role;
import com.stride.onboarding.auth.model.RoleAssignment;
import com.stride.onboarding.auth.model.UserAccount;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.model.Person;
import com.stride.onboarding.shared.model.StatusCodes;
import com.stride.onboarding.shared.util.TextValues;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Converts merchant user records: an invite request into new {@code person}, {@code user_account},
 * {@code organisation_user} and {@code role_assignment} rows, and those rows into the response DTO.
 * Pure conversion: no repository calls, no business rules.
 */
@Component
public class MerchantUserMapper {

    /** @param email already trimmed and in lower case */
    public Person toNewPerson(final MerchantUserDtos.Create request, final String email) {
        Person person = new Person();
        person.setFirstName(request.firstName().trim());
        person.setMiddleName(TextValues.trimOrNull(request.middleName()));
        person.setLastName(request.lastName().trim());
        person.setEmail(email);
        person.setPhoneNumber(TextValues.trimOrNull(request.phoneNumber()));
        return person;
    }

    /** A merchant account that must change its initial password at first sign-in. */
    public UserAccount toNewUserAccount(final long personId, final String username, final String initialPasswordHash) {
        UserAccount account = new UserAccount();
        account.setUserType(MerchantCodes.MERCHANT_ROLE);
        account.setPersonId(personId);
        account.setUsername(username);
        account.setPasswordHash(initialPasswordHash);
        account.setPasswordChangeRequired(true);
        account.setStatus(StatusCodes.ACTIVE);
        return account;
    }

    /** The link that makes an account a user of one merchant. */
    public OrganisationUser toNewOrganisationUser(final long merchantId, final long userAccountId, final String jobTitle,
                                                  final Instant now) {
        OrganisationUser link = new OrganisationUser();
        link.setOrganisationId(merchantId);
        link.setUserAccountId(userAccountId);
        link.setJobTitle(jobTitle);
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
    public MerchantUserDtos.Item toUserItemDto(final OrganisationUser link, final UserAccount account, final Person person,
                                               final List<String> roleCodes, final boolean beneficialOwner) {
        return MerchantUserDtos.Item.builder()
                .id(link.getId())
                .userAccountId(account.getId())
                .personId(person.getId())
                .firstName(person.getFirstName())
                .middleName(person.getMiddleName())
                .lastName(person.getLastName())
                .email(person.getEmail())
                .phoneNumber(person.getPhoneNumber())
                .jobTitle(link.getJobTitle())
                .status(link.getStatus())
                .statusDescription(link.getStatusDescription())
                .accountStatus(account.getStatus())
                .locked(false)
                .passwordChangeRequired(account.isPasswordChangeRequired())
                .owner(beneficialOwner)
                .roles(roleCodes)
                .createdAt(link.getCreatedAt())
                .updatedAt(link.getUpdatedAt())
                .build();
    }

    public MerchantUserDtos.RoleOption toRoleOptionDto(final Role role) {
        return new MerchantUserDtos.RoleOption(role.getCode(), role.getName(), role.getDescription());
    }
}
