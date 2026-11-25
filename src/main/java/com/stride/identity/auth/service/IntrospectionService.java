package com.stride.identity.auth.service;

import com.stride.identity.platform.accesscontrol.ActiveRoleAssignments;
import com.stride.identity.platform.accesscontrol.RoleAssignmentAuthorityResolver;

import com.stride.identity.auth.dto.IntrospectionSnapshot;
import com.stride.identity.auth.dto.RoleGrant;
import com.stride.identity.auth.dto.UserGrants;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.security.AccessSession;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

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

    private static final IntrospectionSnapshot NOTHING_GRANTED = new IntrospectionSnapshot(Set.of(), new UserGrants(null, List.of()));

    private final ActiveRoleAssignments activeRoleAssignments;

    /** Roles and grants from one read of the principal's live assignments. API clients hold none. */
    public IntrospectionSnapshot snapshotFor(final AccessSession session) {
        if (!session.isUser()) {
            return NOTHING_GRANTED;
        }
        List<RoleAssignment> assignments = liveAssignments(session.principalId());
        List<RoleGrant> roleGrants = assignments.stream()
                .map(assignment -> new RoleGrant(assignment.getRole().getCode(), assignment.getOrganisationId()))
                .toList();
        Set<String> roleCodes = roleGrants.stream().map(RoleGrant::role).collect(toUnmodifiableSet());
        return new IntrospectionSnapshot(roleCodes, new UserGrants(singleMerchantIdOrNull(roleGrants), roleGrants));
    }

    private List<RoleAssignment> liveAssignments(final long userAccountId) {
        return activeRoleAssignments.forUser(userAccountId).stream()
                .filter(assignment -> ActiveRoleAssignments.isGlobal(assignment)
                        || activeRoleAssignments.isActiveMemberOf(assignment.getOrganisationId(), userAccountId))
                .toList();
    }

    /** The merchant id when every merchant grant is for the same merchant; {@code null} otherwise. */
    private static Long singleMerchantIdOrNull(final List<RoleGrant> roleGrants) {
        List<Long> merchantIds = roleGrants.stream().map(RoleGrant::organisationId).filter(Objects::nonNull).distinct().toList();
        return merchantIds.size() == 1 ? merchantIds.getFirst() : null;
    }
}
