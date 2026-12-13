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

/** Reads the current user's profile and grants without requiring staff administration permission. */
@Service
@RequiredArgsConstructor
public class CurrentUserService {
    private final UserAccountRepository accounts;
    private final PersonRepository people;
    private final ActiveRoleAssignments assignments;

    @Transactional(readOnly = true)
    public CurrentUserResponse get(AccessSession session) {
        if (!session.isUser()) throw new NotFoundException("User account not found.");
        UserAccount account = accounts.findById(session.principalId())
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
        var user = new CurrentUserResponse.User(account.getId(), account.getUserType(), account.getUsername(), person.getFirstName(),
                person.getMiddleName(), person.getLastName(), person.getEmail(), person.getPhoneNumber(),
                account.getStatus(), account.isPasswordChangeRequired());
        return new CurrentUserResponse(user, roles, grants);
    }
}
