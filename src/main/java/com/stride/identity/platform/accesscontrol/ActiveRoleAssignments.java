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
        boolean accountMayUseRoles = userAccountRepository.findById(userAccountId)
                .map(account -> account.canUseRoles() && channelAllowed(account))
                .orElse(false);
        return accountMayUseRoles ? roleAssignmentRepository.findActiveByUserAccountId(userAccountId) : List.of();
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
