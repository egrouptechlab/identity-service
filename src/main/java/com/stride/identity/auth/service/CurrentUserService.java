package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.CurrentUserResponse;
import com.stride.identity.platform.accesscontrol.ActiveRoleAssignments;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Reads the current user's profile and grants without requiring user-management permission.
 */
@Service
@RequiredArgsConstructor
public class CurrentUserService {
    private final UserAccountRepository userAccountRepository;
    private final PersonRepository personRepository;
    private final ActiveRoleAssignments activeRoleAssignments;

    private static List<String> roleCodes(List<Role> roles) {
        return roles.stream().map(Role::getCode).distinct().sorted().toList();
    }

    private static List<CurrentUserResponse.Grant> permissionGrants(List<Role> roles) {
        return roles.stream()
                .flatMap(role -> role.permissionCodes().stream())
                .distinct()
                .sorted()
                .map(CurrentUserResponse.Grant::new)
                .toList();
    }

    /** The organisation id when every assignment is for the same organisation; {@code null} otherwise. */
    private static Long singleOrganisationIdOrNull(List<RoleAssignment> assignments) {
        List<Long> organisationIds = assignments.stream().map(RoleAssignment::getOrganisationId).filter(Objects::nonNull).distinct().toList();
        return organisationIds.size() == 1 ? organisationIds.getFirst() : null;
    }

    private static CurrentUserResponse.User toUser(UserAccount account, Person person) {
        return CurrentUserResponse.User.builder()
                .id(account.getId())
                .userType(account.getUserType())
                .username(account.getUsername())
                .firstName(person.getFirstName())
                .middleName(person.getMiddleName())
                .lastName(person.getLastName())
                .email(person.getEmail())
                .phoneNumber(person.getPhoneNumber())
                .status(account.getStatus().name())
                .passwordChangeRequired(account.isPasswordChangeRequired())
                .build();
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse getCurrentUser(AccessSession session) {
        if (!session.isUser()) throw new NotFoundException("User account not found.");
        UserAccount account = userAccountRepository.findById(session.principalId())
                .orElseThrow(() -> new NotFoundException("User account not found."));
        Person person = personRepository.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new NotFoundException("Person not found."));
        // Empty when the account may not use its roles, e.g. before it changes its first password.
        List<RoleAssignment> liveAssignments = activeRoleAssignments.usable(account.getId());
        List<Role> roles = liveAssignments.stream().map(RoleAssignment::getRole).toList();
        return CurrentUserResponse.builder()
                .user(toUser(account, person))
                .roles(roleCodes(roles))
                .grants(permissionGrants(roles))
                .organisationId(singleOrganisationIdOrNull(liveAssignments))
                .build();
    }
}
