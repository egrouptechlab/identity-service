package com.stride.identity.auth.service;

import com.stride.identity.auth.model.IntrospectionSnapshot;
import com.stride.identity.auth.model.RoleGrant;
import com.stride.identity.auth.model.UserGrants;
import com.stride.identity.platform.accesscontrol.ActiveRoleAssignments;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentAuthorityResolver;
import com.stride.identity.platform.security.AccessSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import static java.util.stream.Collectors.toUnmodifiableSet;

/**
 * Resolves what {@code /identity/auth/validate} reports about a signed-in principal: its role
 * codes ({@code X-User-Roles}) and its role grants ({@code X-User-Grants}).
 *
 * <p>This reports {@code role.code}; {@link RoleAssignmentAuthorityResolver} authorizes with
 * {@code permission.code}. Both read the same assignments through {@link ActiveRoleAssignments}.</p>
 */
@Service
@RequiredArgsConstructor
public class IntrospectionService {

    private final ActiveRoleAssignments activeRoleAssignments;
    private final ClientCredentialService clientCredentials;

    /**
     *
     * The merchant id when every merchant grant is for the same merchant; {@code null} otherwise.
     */
    private static Long singleMerchantIdOrNull(List<RoleGrant> roleGrants) {
        List<Long> merchantIds = roleGrants.stream().map(RoleGrant::getOrganisationId).filter(Objects::nonNull).distinct().toList();
        return merchantIds.size() == 1 ? merchantIds.getFirst() : null;
    }

    /**
     * Roles and grants from current assignments, scoped to the principal's merchant.
     */
    public IntrospectionSnapshot resolveGrants(AccessSession session) {
        if (!session.isUser()) {
            return clientCredentials.resolveGrants(session.getPrincipalId());
        }
        List<RoleAssignment> assignments = liveAssignments(session.getPrincipalId());
        List<RoleGrant> roleGrants = assignments.stream()
                .map(assignment -> new RoleGrant(assignment.getRole().getCode(), assignment.getOrganisationId()))
                .toList();
        Set<String> roleCodes = roleGrants.stream().map(RoleGrant::getRole).collect(toUnmodifiableSet());
        return new IntrospectionSnapshot(roleCodes, new UserGrants(singleMerchantIdOrNull(roleGrants), roleGrants));
    }

    private List<RoleAssignment> liveAssignments(long userAccountId) {
        return activeRoleAssignments.forUser(userAccountId).stream()
                .filter(assignment -> assignment.isGlobal()
                        || activeRoleAssignments.isActiveMemberOf(assignment.getOrganisationId(), userAccountId))
                .toList();
    }
}
