package com.stride.identity.auth.service;

import com.stride.identity.platform.accesscontrol.ActiveRoleAssignments;
import com.stride.identity.platform.reference.MerchantUserStatus;
import com.stride.identity.platform.reference.AccountStatus;
import com.stride.identity.platform.reference.ChannelAccessStatus;

import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.account.AccountCodes;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.account.UserChannelAccess;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.auth.model.SessionGrants;
import com.stride.identity.auth.model.UserGrants;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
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
@DisplayName("SessionGrantsResolver: role codes and grants for X-User-Roles / X-User-Grants")
class SessionGrantsResolverTest {

    @Mock
    private RoleAssignmentRepository roleAssignmentRepository;
    @Mock
    private UserAccountRepository userAccountRepository;
    @Mock
    private OrganisationUserRepository organisationUserRepository;
    @Mock
    private UserChannelAccessRepository userChannelAccessRepository;
    @Mock
    private ClientCredentialService clientCredentials;

    private SessionGrantsResolver sessionGrantsResolver;

    @BeforeEach
    void setUp() {
        sessionGrantsResolver = new SessionGrantsResolver(
                new ActiveRoleAssignments(roleAssignmentRepository, userAccountRepository, organisationUserRepository,
                        userChannelAccessRepository),
                clientCredentials);
        var account = new UserAccount();
        account.setStatus(AccountStatus.ACTIVE);
        org.mockito.Mockito.lenient().when(userAccountRepository.findById(7L)).thenReturn(java.util.Optional.of(account));
    }

    private static AccessSession userSession(long userAccountId) {
        return new AccessSession(PrincipalType.USER, userAccountId, "fam");
    }

    private static AccessSession apiClientSession(long apiClientId) {
        return new AccessSession(PrincipalType.API_CLIENT, apiClientId, "fam");
    }

    private static Role roleWith(String code) throws Exception {
        Role role = new Role();
        set(role, "code", code);
        return role;
    }

    private static RoleAssignment assignmentFor(Role role) throws Exception {
        RoleAssignment assignment = new RoleAssignment();
        set(assignment, "role", role);
        return assignment;
    }

    private static void set(Object target, String field, Object value) throws Exception {
        ReflectionTestUtils.setField(target, field, value);
    }

    @Test
    void rolesForAUserWithTwoAssignmentsReturnsBothRoleCodesNotPermissionCodes() throws Exception {
        var session = userSession(7L);
        when(roleAssignmentRepository.findActiveByUserAccountId(7L))
                .thenReturn(List.of(assignmentFor(roleWith("ROLE_MERCHANT")), assignmentFor(roleWith("ROLE_ADMIN"))));

        assertThat(sessionGrantsResolver.resolveGrants(session).getRoles()).containsExactlyInAnyOrder("ROLE_MERCHANT", "ROLE_ADMIN");
    }

    @Test
    void sameFinanceTeamRoleRetainsGlobalAndMerchantAssignmentsForOneUser() throws Exception {
        Role role = roleWith("FINANCE_TEAM");
        RoleAssignment global = assignmentFor(role);
        RoleAssignment merchant = assignmentFor(role);
        merchant.setOrganisationId(81L);
        OrganisationUser membership = new OrganisationUser();
        membership.setStatus(MerchantUserStatus.ACTIVE);
        when(roleAssignmentRepository.findActiveByUserAccountId(7L))
                .thenReturn(List.of(global, merchant));
        when(organisationUserRepository.findByOrganisationIdAndUserAccountIdAndDeletedFalse(81L, 7L))
                .thenReturn(java.util.Optional.of(membership));

        var sessionGrants = sessionGrantsResolver.resolveGrants(userSession(7L));

        assertThat(sessionGrants.getRoles()).containsExactly("FINANCE_TEAM");
        assertThat(sessionGrants.getGrants().getRoleGrants()).containsExactly(
                new com.stride.identity.auth.model.RoleGrant("FINANCE_TEAM", null),
                new com.stride.identity.auth.model.RoleGrant("FINANCE_TEAM", 81L));
    }

    @Test
    void rolesForAnApiClientComeFromCurrentClientAssignments() {
        var sessionGrants = new SessionGrants(java.util.Set.of("MERCHANT_MAKER"), new UserGrants(12L, List.of()));
        when(clientCredentials.resolveGrants(1L)).thenReturn(sessionGrants);
        assertThat(sessionGrantsResolver.resolveGrants(apiClientSession(1L))).isEqualTo(sessionGrants);
    }

    @Test
    void grantsForAUserWithNoRoleAssignmentsIsEmptyNotNull() {
        var session = userSession(7L);
        when(roleAssignmentRepository.findActiveByUserAccountId(7L)).thenReturn(List.of());

        var grants = sessionGrantsResolver.resolveGrants(session).getGrants();

        assertThat(grants.getOrganisationId()).isNull();
        assertThat(grants.getRoleGrants()).isEmpty();
    }

    @Test
    void organisationScopedRoleStaysUsableForARealMerchantAccountWithActivePortalAccessAndMembership()
            throws Exception {
        var account = new UserAccount();
        account.setId(7L);
        account.setStatus(AccountStatus.ACTIVE);
        account.setUserType(AccountCodes.MERCHANT_USER_TYPE);
        when(userAccountRepository.findById(7L)).thenReturn(java.util.Optional.of(account));
        UserChannelAccess portalAccess = new UserChannelAccess();
        portalAccess.setStatus(ChannelAccessStatus.ACTIVE);
        when(userChannelAccessRepository.findByUserAccountIdAndChannel(7L, AccountCodes.MERCHANT_PORTAL_CHANNEL))
                .thenReturn(java.util.Optional.of(portalAccess));
        Role role = roleWith("FINANCE_TEAM");
        RoleAssignment merchantScoped = assignmentFor(role);
        merchantScoped.setOrganisationId(81L);
        OrganisationUser membership = new OrganisationUser();
        membership.setStatus(MerchantUserStatus.ACTIVE);
        when(roleAssignmentRepository.findActiveByUserAccountId(7L)).thenReturn(List.of(merchantScoped));
        when(organisationUserRepository.findByOrganisationIdAndUserAccountIdAndDeletedFalse(81L, 7L))
                .thenReturn(java.util.Optional.of(membership));

        var sessionGrants = sessionGrantsResolver.resolveGrants(userSession(7L));

        assertThat(sessionGrants.getRoles()).containsExactly("FINANCE_TEAM");
        assertThat(sessionGrants.getGrants().getRoleGrants())
                .containsExactly(new com.stride.identity.auth.model.RoleGrant("FINANCE_TEAM", 81L));
    }

    @Test
    void realMerchantAccountWithNoPortalChannelRowGetsNoGrants() {
        var account = new UserAccount();
        account.setId(7L);
        account.setStatus(AccountStatus.ACTIVE);
        account.setUserType(AccountCodes.MERCHANT_USER_TYPE);
        when(userAccountRepository.findById(7L)).thenReturn(java.util.Optional.of(account));
        when(userChannelAccessRepository.findByUserAccountIdAndChannel(7L, AccountCodes.MERCHANT_PORTAL_CHANNEL))
                .thenReturn(java.util.Optional.empty());

        var sessionGrants = sessionGrantsResolver.resolveGrants(userSession(7L));

        assertThat(sessionGrants.getRoles()).isEmpty();
        assertThat(sessionGrants.getGrants().getRoleGrants()).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(roleAssignmentRepository);
    }

    @Test
    void passwordChangeRequiredSuppressesDownstreamGrants() throws Exception {
        var account = new UserAccount();
        account.setStatus(AccountStatus.ACTIVE);
        account.setPasswordChangeRequired(true);
        when(userAccountRepository.findById(7L)).thenReturn(java.util.Optional.of(account));

        var sessionGrants = sessionGrantsResolver.resolveGrants(userSession(7L));
        assertThat(sessionGrants.getRoles()).isEmpty();
        assertThat(sessionGrants.getGrants().getRoleGrants()).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(roleAssignmentRepository);
    }
}
