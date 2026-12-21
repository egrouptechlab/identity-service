package com.stride.identity.auth.service;

import com.stride.identity.platform.accesscontrol.ActiveRoleAssignments;

import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.auth.dto.IntrospectionSnapshot;
import com.stride.identity.auth.dto.UserGrants;
import com.stride.identity.platform.security.AccessSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("IntrospectionService: role codes and grants for X-User-Roles / X-User-Grants")
class IntrospectionServiceTest {

    @Mock
    private RoleAssignmentRepository roleAssignmentRepository;
    @Mock private UserAccountRepository userAccountRepository;
    @Mock private OrganisationUserRepository organisationUserRepository;
    @Mock private ClientCredentialService clientCredentials;

    private IntrospectionService introspectionService;

    @BeforeEach
    void setUp() {
        introspectionService = new IntrospectionService(
                new ActiveRoleAssignments(roleAssignmentRepository, userAccountRepository, organisationUserRepository,
                        org.mockito.Mockito.mock(com.stride.identity.platform.account.UserChannelAccessRepository.class)), clientCredentials);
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
        ReflectionTestUtils.setField(target, field, value);
    }

    @Test
    void rolesForAUserWithTwoAssignmentsReturnsBothRoleCodesNotPermissionCodes() throws Exception {
        var session = userSession(7L);
        when(roleAssignmentRepository.findActiveByUserAccountId(7L))
                .thenReturn(List.of(assignmentFor(roleWith("ROLE_MERCHANT")), assignmentFor(roleWith("ROLE_ADMIN"))));

        assertThat(introspectionService.snapshotFor(session).getRoles()).containsExactlyInAnyOrder("ROLE_MERCHANT", "ROLE_ADMIN");
    }

    @Test
    void sameFinanceTeamRoleRetainsGlobalAndMerchantAssignmentsForOneUser() throws Exception {
        Role role = roleWith("FINANCE_TEAM");
        RoleAssignment global = assignmentFor(role);
        RoleAssignment merchant = assignmentFor(role);
        merchant.setOrganisationId(81L);
        OrganisationUser membership = new OrganisationUser();
        membership.setStatus("ACTIVE");
        when(roleAssignmentRepository.findActiveByUserAccountId(7L))
                .thenReturn(List.of(global, merchant));
        when(organisationUserRepository.findByOrganisationIdAndUserAccountIdAndDeletedFalse(81L, 7L))
                .thenReturn(java.util.Optional.of(membership));

        var snapshot = introspectionService.snapshotFor(userSession(7L));

        assertThat(snapshot.getRoles()).containsExactly("FINANCE_TEAM");
        assertThat(snapshot.getGrants().getRoleGrants()).containsExactly(
                new com.stride.identity.auth.dto.RoleGrant("FINANCE_TEAM", null),
                new com.stride.identity.auth.dto.RoleGrant("FINANCE_TEAM", 81L));
    }

    @Test
    void rolesForAnApiClientComeFromCurrentClientAssignments() {
        var snapshot = new IntrospectionSnapshot(java.util.Set.of("MERCHANT_MAKER"), new UserGrants(12L, List.of()));
        when(clientCredentials.snapshotFor(1L)).thenReturn(snapshot);
        assertThat(introspectionService.snapshotFor(apiClientSession(1L))).isEqualTo(snapshot);
    }

    @Test
    void grantsForAUserWithNoRoleAssignmentsIsEmptyNotNull() {
        var session = userSession(7L);
        when(roleAssignmentRepository.findActiveByUserAccountId(7L)).thenReturn(List.of());

        var grants = introspectionService.snapshotFor(session).getGrants();

        assertThat(grants.getOrganisationId()).isNull();
        assertThat(grants.getRoleGrants()).isEmpty();
    }

    @Test
    void passwordChangeRequiredSuppressesDownstreamGrants() throws Exception {
        var account = new UserAccount();
        account.setStatus("ACTIVE");
        account.setPasswordChangeRequired(true);
        when(userAccountRepository.findById(7L)).thenReturn(java.util.Optional.of(account));

        var snapshot = introspectionService.snapshotFor(userSession(7L));
        assertThat(snapshot.getRoles()).isEmpty();
        assertThat(snapshot.getGrants().getRoleGrants()).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(roleAssignmentRepository);
    }
}
