package com.stride.identity.platform.accesscontrol;

import com.stride.identity.platform.account.AccountCodes;
import com.stride.identity.platform.reference.MerchantUserStatus;
import com.stride.identity.platform.reference.ChannelAccessStatus;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The role-assignment rules shared by request authorization ({@link RoleAssignmentAuthorityResolver})
 * and the token validation headers (the auth module's {@code SessionGrantsResolver}), kept in one place so they can't drift:
 *
 * <ol>
 *     <li>a user whose account can't sign in, or who must change their password first, holds no roles;</li>
 *     <li>a merchant-scoped role counts only while the user's link to that merchant is {@code ACTIVE};</li>
 *     <li>a back-office user whose back-office channel access is {@code BLOCKED} holds no roles, and a
 *     merchant user holds roles only while their merchant portal channel access is {@code ACTIVE}.</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class ActiveRoleAssignments {

    private final RoleAssignmentRepository roleAssignmentRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrganisationUserRepository organisationUserRepository;
    private final UserChannelAccessRepository userChannelAccessRepository;

    /** Every live assignment of the user, or none when the account may not use its roles yet. */
    public List<RoleAssignment> forUser(long userAccountId) {
        return accountMayUseRoles(userAccountId) ? roleAssignmentRepository.findActiveByUserAccountId(userAccountId) : List.of();
    }

    /**
     * {@code true} iff some user could use {@code permissionCode} on a platform-wide route (such as
     * {@code /roles}) right now, by exactly the rules request authorization applies: a live global
     * assignment to a live role that grants it, held by an account that passes rules 1 and 3 above.
     * A merchant-scoped assignment never counts — it applies only on that merchant's own routes.
     * The roles and permissions editor checks this before letting the last holder of
     * {@code backoffice.role.manage} go.
     */
    public boolean existsActiveHumanHolder(String permissionCode) {
        return roleAssignmentRepository.findActiveUserAssignmentsGranting(permissionCode).stream()
                .filter(RoleAssignment::isGlobal)
                .map(RoleAssignment::getUserAccountId)
                .distinct()
                .anyMatch(this::accountMayUseRoles);
    }

    private boolean accountMayUseRoles(long userAccountId) {
        return userAccountRepository.findById(userAccountId)
                .map(account -> account.canUseRoles() && channelAllowed(account))
                .orElse(false);
    }

    private boolean channelAllowed(UserAccount account) {
        if (account.isBackOffice()) {
            return userChannelAccessRepository.findByUserAccountIdAndChannel(account.getId(), AccountCodes.BACK_OFFICE_CHANNEL)
                    .map(access -> access.getStatus() != ChannelAccessStatus.BLOCKED).orElse(true);
        }
        if (account.isMerchant()) {
            return userChannelAccessRepository.findByUserAccountIdAndChannel(account.getId(), AccountCodes.MERCHANT_PORTAL_CHANNEL)
                    .map(access -> access.getStatus() == ChannelAccessStatus.ACTIVE).orElse(false);
        }
        return true;
    }

    /** {@code true} while the user's link to the merchant exists and is {@code ACTIVE}. */
    public boolean isActiveMemberOf(long organisationId, long userAccountId) {
        return organisationUserRepository.findByOrganisationIdAndUserAccountIdAndDeletedFalse(organisationId, userAccountId)
                .map(link -> link.getStatus() == MerchantUserStatus.ACTIVE)
                .orElse(false);
    }

    /** Every live assignment the user may currently use: global, or merchant-scoped while they
     * remain an active member of that organisation. */
    public List<RoleAssignment> usable(long userAccountId) {
        return forUser(userAccountId).stream()
                .filter(assignment -> assignment.isGlobal() || isActiveMemberOf(assignment.getOrganisationId(), userAccountId))
                .toList();
    }
}
