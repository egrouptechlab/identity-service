package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.CurrentUserResponse;
import com.stride.identity.platform.reference.AccountStatus;
import com.stride.identity.platform.accesscontrol.ActiveRoleAssignments;
import com.stride.identity.platform.accesscontrol.Permission;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import com.stride.identity.shared.exception.NotFoundException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** What {@code GET /identity/auth/me} tells the portal about the signed-in user. */
@ExtendWith(MockitoExtension.class)
class CurrentUserServiceTest {

    private static final AccessSession SESSION = new AccessSession(PrincipalType.USER, 7L, "family");

    @Mock
    UserAccountRepository accounts;
    @Mock
    PersonRepository people;
    @Mock
    ActiveRoleAssignments assignments;
    @InjectMocks
    CurrentUserService service;

    @Test
    void returnsTheAccountAndPersonDetails() {
        givenAccount();
        when(assignments.usable(7L)).thenReturn(List.of());

        CurrentUserResponse.User user = service.getCurrentUser(SESSION).getUser();

        assertThat(user.getId()).isEqualTo(7L);
        assertThat(user.getUserType()).isEqualTo("STAFF");
        assertThat(user.getUsername()).isEqualTo("ann");
        assertThat(user.getFirstName()).isEqualTo("Ann");
        assertThat(user.getLastName()).isEqualTo("Owner");
        assertThat(user.getEmail()).isEqualTo("ann@example.com");
        assertThat(user.getStatus()).isEqualTo("ACTIVE");
        assertThat(user.isPasswordChangeRequired()).isTrue();
    }

    @Test
    void mergesRolesAndPermissionsWithoutDuplicatesInOrder() {
        givenAccount();
        when(assignments.usable(7L))
                .thenReturn(List.of(assignment(null, "STAFF_ADMIN", "backoffice.staff.manage", "backoffice.audit.view"), assignment(null, "AUDITOR", "backoffice.audit.view")));

        CurrentUserResponse response = service.getCurrentUser(SESSION);

        assertThat(response.getRoles()).containsExactly("AUDITOR", "STAFF_ADMIN");
        assertThat(response.getGrants()).containsExactly(new CurrentUserResponse.Grant("backoffice.audit.view"), new CurrentUserResponse.Grant("backoffice.staff.manage"));
    }

    @Test
    void aMerchantUsersGrantsAndOrganisationIdComeFromTheirOrganisationScopedRole() {
        givenAccount();
        when(assignments.usable(7L)).thenReturn(List.of(assignment(9L, "MERCHANT_CHECKER", "merchant.dashboard.view")));

        CurrentUserResponse response = service.getCurrentUser(SESSION);

        assertThat(response.getRoles()).contains("MERCHANT_CHECKER");
        assertThat(response.getGrants()).contains(new CurrentUserResponse.Grant("merchant.dashboard.view"));
        assertThat(response.getOrganisationId()).isEqualTo(9L);
    }

    @Test
    void organisationIdIsNullWhenAssignmentsSpanMoreThanOneOrganisation() {
        givenAccount();
        when(assignments.usable(7L)).thenReturn(List.of(
                assignment(9L, "MERCHANT_CHECKER", "merchant.dashboard.view"),
                assignment(11L, "MERCHANT_ADMIN", "merchant.user.manage")));

        CurrentUserResponse response = service.getCurrentUser(SESSION);

        assertThat(response.getOrganisationId()).isNull();
        assertThat(response.getRoles()).containsExactlyInAnyOrder("MERCHANT_ADMIN", "MERCHANT_CHECKER");
        assertThat(response.getGrants()).containsExactlyInAnyOrder(
                new CurrentUserResponse.Grant("merchant.dashboard.view"),
                new CurrentUserResponse.Grant("merchant.user.manage"));
    }

    @Test
    void organisationIdIsNullForAStaffUser() {
        givenAccount();
        when(assignments.usable(7L)).thenReturn(List.of(assignment(null, "STAFF_ADMIN", "backoffice.staff.manage")));

        CurrentUserResponse response = service.getCurrentUser(SESSION);

        assertThat(response.getOrganisationId()).isNull();
    }

    @Test
    void anApiClientHasNoCurrentUser() {
        var client = new AccessSession(PrincipalType.API_CLIENT, 9L, "family");

        assertThatThrownBy(() -> service.getCurrentUser(client)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(accounts, people, assignments);
    }

    private void givenAccount() {
        var account = new UserAccount();
        account.setId(7L);
        account.setPersonId(3L);
        account.setUserType("STAFF");
        account.setUsername("ann");
        account.setStatus(AccountStatus.ACTIVE);
        account.setPasswordChangeRequired(true);
        var person = new Person();
        person.setFirstName("Ann");
        person.setLastName("Owner");
        person.setEmail("ann@example.com");
        when(accounts.findById(7L)).thenReturn(Optional.of(account));
        when(people.findByIdAndDeletedFalse(3L)).thenReturn(Optional.of(person));
    }

    private static RoleAssignment assignment(Long organisationId, String roleCode, String... permissionCodes) {
        var role = new Role();
        ReflectionTestUtils.setField(role, "code", roleCode);
        ReflectionTestUtils.setField(role, "permissions", Arrays.stream(permissionCodes).map(code -> {
            var permission = new Permission();
            ReflectionTestUtils.setField(permission, "code", code);
            return permission;
        }).collect(Collectors.toSet()));
        var assignment = new RoleAssignment();
        assignment.setRole(role);
        assignment.setOrganisationId(organisationId);
        return assignment;
    }
}
