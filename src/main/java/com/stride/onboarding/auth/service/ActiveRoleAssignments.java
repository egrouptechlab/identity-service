package com.stride.onboarding.auth.service;

import com.stride.onboarding.auth.model.RoleAssignment;
import com.stride.onboarding.auth.model.UserAccount;
import com.stride.onboarding.auth.repository.OrganisationUserRepository;
import com.stride.onboarding.auth.repository.RoleAssignmentRepository;
import com.stride.onboarding.auth.repository.UserAccountRepository;
import com.stride.onboarding.shared.model.StatusCodes;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The role-assignment rules shared by request authorization ({@link RoleAssignmentAuthorityResolver})
 * and header introspection ({@link IntrospectionService}), kept in one place so they can't drift:
 *
 * <ol>
 *     <li>a user whose account can't sign in, or who must change their password first, holds no roles;</li>
 *     <li>a merchant-scoped role counts only while the user's link to that merchant is {@code ACTIVE}.</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class ActiveRoleAssignments {

    private final RoleAssignmentRepository roleAssignmentRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrganisationUserRepository organisationUserRepository;

    /** Every live assignment of the user, or none when the account may not use its roles yet. */
    public List<RoleAssignment> forUser(final long userAccountId) {
        boolean accountMayUseRoles = userAccountRepository.findById(userAccountId)
                .map(UserAccount::canUseRoles)
                .orElse(false);
        return accountMayUseRoles ? roleAssignmentRepository.findByUserAccountId(userAccountId) : List.of();
    }

    /** {@code true} while the user's link to the merchant exists and is {@code ACTIVE}. */
    public boolean isActiveMemberOf(final long organisationId, final long userAccountId) {
        return organisationUserRepository.findByOrganisationIdAndUserAccountIdAndDeletedFalse(organisationId, userAccountId)
                .map(link -> StatusCodes.ACTIVE.equals(link.getStatus()))
                .orElse(false);
    }

    /** {@code true} for a platform-wide role (no merchant). */
    public static boolean isGlobal(final RoleAssignment assignment) {
        return assignment.getOrganisationId() == null;
    }
}
