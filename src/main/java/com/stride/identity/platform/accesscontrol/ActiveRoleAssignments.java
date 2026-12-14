package com.stride.identity.platform.accesscontrol;


import com.stride.identity.platform.account.AccountCodes;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import com.stride.identity.platform.reference.StatusCodes;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The role-assignment rules shared by request authorization ({@link RoleAssignmentAuthorityResolver})
 * and header introspection (the auth module's {@code IntrospectionService}), kept in one place so they can't drift:
 *
 * <ol>
 *     <li>a user whose account can't sign in, or who must change their password first, holds no roles;</li>
 *     <li>a merchant-scoped role counts only while the user's link to that merchant is {@code ACTIVE};</li>
 *     <li>a back-office user whose back-office channel access is {@code BLOCKED} holds no roles.</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class ActiveRoleAssignments {

    private final RoleAssignmentRepository roleAssignmentRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrganisationUserRepository organisationUserRepository;
    private final UserChannelAccessRepository channelAccess;

    /** Every live assignment of the user, or none when the account may not use its roles yet. */
    public List<RoleAssignment> forUser(final long userAccountId) {
        boolean accountMayUseRoles = userAccountRepository.findById(userAccountId)
                .map(account -> account.canUseRoles() && backOfficeAllowed(account))
                .orElse(false);
        return accountMayUseRoles ? roleAssignmentRepository.findByUserAccountIdAndDeletedFalseAndRole_DeletedFalse(userAccountId) : List.of();
    }

    private boolean backOfficeAllowed(UserAccount account) {
        return !AccountCodes.BACK_OFFICE_USER_TYPE.equals(account.getUserType()) || channelAccess
                .findByUserAccountIdAndChannel(account.getId(), AccountCodes.BACK_OFFICE_CHANNEL)
                .map(access -> !AccountCodes.CHANNEL_BLOCKED.equals(access.getStatus())).orElse(true);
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
