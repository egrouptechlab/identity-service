package com.stride.onboarding.auth.service;

import com.stride.onboarding.auth.model.Role;
import com.stride.onboarding.auth.model.RoleAssignment;
import com.stride.onboarding.auth.repository.RoleAssignmentRepository;
import com.stride.onboarding.auth.repository.UserAccountRepository;
import com.stride.onboarding.auth.repository.OrganisationUserRepository;
import com.stride.onboarding.auth.model.UserAccount;
import com.stride.onboarding.shared.dto.AccessSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("IntrospectionService: role codes and grants for X-User-Roles / X-User-Grants")
class IntrospectionServiceTest {

    @Mock
    private RoleAssignmentRepository roleAssignmentRepository;
    @Mock private UserAccountRepository userAccountRepository;
    @Mock private OrganisationUserRepository organisationUserRepository;

    private IntrospectionService introspectionService;

    @BeforeEach
    void setUp() {
        introspectionService = new IntrospectionService(
                new ActiveRoleAssignments(roleAssignmentRepository, userAccountRepository, organisationUserRepository));
        var account = new UserAccount();
        account.setStatus("ACTIVE");
        org.mockito.Mockito.lenient().when(userAccountRepository.findById(7L)).thenReturn(java.util.Optional.of(account));
    }

    private static AccessSession userSession(final long userAccountId) {
        return new AccessSession(AccessSession.PrincipalType.USER, userAccountId, "fam");
    }

    private static AccessSession apiClientSession(final long apiClientId) {
        return new AccessSession(AccessSession.PrincipalType.API_CLIENT, apiClientId, "fam");
    }

    private static Role roleWith(final String code) throws Exception {
        Role role = new Role();
        set(role, "code", code);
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
    void rolesForAUserWithTwoAssignmentsReturnsBothRoleCodesNotPermissionCodes() throws Exception {
        var session = userSession(7L);
        when(roleAssignmentRepository.findByUserAccountId(7L))
                .thenReturn(List.of(assignmentFor(roleWith("ROLE_MERCHANT")), assignmentFor(roleWith("ROLE_ADMIN"))));

        assertThat(introspectionService.snapshotFor(session).roles()).containsExactlyInAnyOrder("ROLE_MERCHANT", "ROLE_ADMIN");
    }

    @Test
    void rolesForAnApiClientPrincipalIsEmpty() {
        assertThat(introspectionService.snapshotFor(apiClientSession(1L)).roles()).isEmpty();
    }

    @Test
    void grantsForAUserWithNoRoleAssignmentsIsEmptyNotNull() {
        var session = userSession(7L);
        when(roleAssignmentRepository.findByUserAccountId(7L)).thenReturn(List.of());

        var grants = introspectionService.snapshotFor(session).grants();

        assertThat(grants.organisationId()).isNull();
        assertThat(grants.roleGrants()).isEmpty();
    }

    @Test
    void passwordChangeRequiredSuppressesDownstreamGrants() throws Exception {
        var account = new UserAccount();
        account.setStatus("ACTIVE");
        account.setPasswordChangeRequired(true);
        when(userAccountRepository.findById(7L)).thenReturn(java.util.Optional.of(account));

        var snapshot = introspectionService.snapshotFor(userSession(7L));
        assertThat(snapshot.roles()).isEmpty();
        assertThat(snapshot.grants().roleGrants()).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(roleAssignmentRepository);
    }
}
