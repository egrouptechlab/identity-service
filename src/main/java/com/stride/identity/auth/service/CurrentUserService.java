package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.CurrentUserResponse;
import com.stride.identity.platform.accesscontrol.ActiveRoleAssignments;
import com.stride.identity.platform.accesscontrol.Permission;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.NotFoundException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads the current user's profile and grants without requiring user-management permission. */
@Service
@RequiredArgsConstructor
public class CurrentUserService {
    private final UserAccountRepository accounts;
    private final PersonRepository people;
    private final ActiveRoleAssignments assignments;

    @Transactional(readOnly = true)
    public CurrentUserResponse get(AccessSession session) {
        if (!session.isUser()) throw new NotFoundException("User account not found.");
        UserAccount account = accounts.findById(session.getPrincipalId())
                .orElseThrow(() -> new NotFoundException("User account not found."));
        Person person = people.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new NotFoundException("Person not found."));
        var global = assignments.forUser(account.getId()).stream()
                .filter(ActiveRoleAssignments::isGlobal).toList();
        List<String> roles = global.stream().map(row -> row.getRole().getCode()).distinct().sorted().toList();
        List<CurrentUserResponse.Grant> grants = account.canUseRoles()
                ? global.stream().flatMap(row -> row.getRole().getPermissions().stream())
                    .map(Permission::getCode).distinct().sorted().map(CurrentUserResponse.Grant::new).toList()
                : List.of();
        CurrentUserResponse.User user = CurrentUserResponse.User.builder()
                .id(account.getId())
                .userType(account.getUserType())
                .username(account.getUsername())
                .firstName(person.getFirstName())
                .middleName(person.getMiddleName())
                .lastName(person.getLastName())
                .email(person.getEmail())
                .phoneNumber(person.getPhoneNumber())
                .status(account.getStatus())
                .passwordChangeRequired(account.isPasswordChangeRequired())
                .build();
        return CurrentUserResponse.builder().user(user).roles(roles).grants(grants).build();
    }
}
