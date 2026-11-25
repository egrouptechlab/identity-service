package com.stride.onboarding.auth.service;

import com.stride.onboarding.auth.model.Permission;
import com.stride.onboarding.auth.model.Role;
import com.stride.onboarding.auth.model.RoleAssignment;
import com.stride.onboarding.auth.repository.RoleAssignmentRepository;
import com.stride.onboarding.auth.repository.UserAccountRepository;
import com.stride.onboarding.auth.repository.OrganisationUserRepository;
import com.stride.onboarding.auth.model.OrganisationUser;
import com.stride.onboarding.auth.model.UserAccount;
import com.stride.onboarding.shared.dto.AccessSession;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RoleAssignmentAuthorityResolver: permission codes from role_assignment -> role -> role_permission")
class RoleAssignmentAuthorityResolverTest {

    @Mock
    private RoleAssignmentRepository roleAssignmentRepository;
    @Mock
    private UserAccountRepository userAccountRepository;
    @Mock
    private OrganisationUserRepository organisationUserRepository;
    @Mock
    private HttpServletRequest request;

    private RoleAssignmentAuthorityResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new RoleAssignmentAuthorityResolver(
                new ActiveRoleAssignments(roleAssignmentRepository, userAccountRepository, organisationUserRepository));
        var account = new UserAccount();
        account.setStatus("ACTIVE");
        org.mockito.Mockito.lenient().when(userAccountRepository.findById(1L)).thenReturn(java.util.Optional.of(account));
    }

    private static Role roleWith(final String... permissionCodes) throws Exception {
        Role role = new Role();
        Set<Permission> permissions = new HashSet<>();
        for (String code : permissionCodes) {
            Permission permission = new Permission();
            set(permission, "code", code);
            permissions.add(permission);
        }
        set(role, "permissions", permissions);
        return role;
    }

    private static RoleAssignment assignmentFor(final Role role) throws Exception {
        RoleAssignment assignment = new RoleAssignment();
        set(assignment, "role", role);
        return assignment;
    }

    private static void set(final Object target, final String field, final Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    @Test
    void returnsPermissionCodesFromEveryRoleTheUserHoldsAcrossAssignments() throws Exception {
        var session = new AccessSession(AccessSession.PrincipalType.USER, 1L, "fam");
        var editRole = roleWith("psp.merchant.edit");
        var viewRole = roleWith("psp.merchant.view");
        when(roleAssignmentRepository.findByUserAccountId(1L))
                .thenReturn(List.of(assignmentFor(editRole), assignmentFor(viewRole)));

        var authorities = resolver.resolveAuthorityCodesForRequest(session, request);

        assertThat(authorities).containsExactlyInAnyOrder("psp.merchant.edit", "psp.merchant.view");
    }

    @Test
    void returnsEmptyWhenTheUserHasNoRoleAssignmentsYet() {
        var session = new AccessSession(AccessSession.PrincipalType.USER, 1L, "fam");
        when(roleAssignmentRepository.findByUserAccountId(1L)).thenReturn(List.of());

        assertThat(resolver.resolveAuthorityCodesForRequest(session, request)).isEmpty();
    }

    @Test
    void returnsEmptyForAnApiClientPrincipalSinceNoAssignmentCanReferenceOneYet() {
        var session = new AccessSession(AccessSession.PrincipalType.API_CLIENT, 1L, "fam");

        assertThat(resolver.resolveAuthorityCodesForRequest(session, request)).isEmpty();
        verifyNoInteractions(roleAssignmentRepository);
    }

    @Test
    void merchantRoleCannotAuthorizeAnotherMerchantsRoute() throws Exception {
        var session = new AccessSession(AccessSession.PrincipalType.USER, 1L, "fam");
        var scoped = assignmentFor(roleWith("psp.merchant.view"));
        scoped.setOrganisationId(12L);
        when(roleAssignmentRepository.findByUserAccountId(1L)).thenReturn(List.of(scoped));
        when(request.getRequestURI()).thenReturn("/api/v1/merchants/99/users");

        assertThat(resolver.resolveAuthorityCodesForRequest(session, request)).isEmpty();

        when(request.getRequestURI()).thenReturn("/api/v1/merchants/12/users");
        var activeLink = new OrganisationUser();
        activeLink.setStatus("ACTIVE");
        when(organisationUserRepository.findByOrganisationIdAndUserAccountIdAndDeletedFalse(12L, 1L))
                .thenReturn(java.util.Optional.of(activeLink));
        assertThat(resolver.resolveAuthorityCodesForRequest(session, request)).containsExactly("psp.merchant.view");
    }
}
