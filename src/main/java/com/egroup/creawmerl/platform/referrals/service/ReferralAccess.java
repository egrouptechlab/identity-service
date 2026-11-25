package com.egroup.creawmerl.platform.referrals.service;

import com.egroup.creawmerl.platform.referrals.model.Referral;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Who may see or answer a referral: a caller with {@code PARTICIPANT_READ} for its from- or its
 * to-pillar sees it; outside those pillars it doesn't exist for them (404). Each change needs its code
 * for the side that makes it: the sending pillar creates, corrects and withdraws, the receiving pillar
 * accepts and declines.
 */
@Component
@RequiredArgsConstructor
class ReferralAccess {

    private final PermissionEvaluator permissionEvaluator;

    /** The pillars the caller may view referrals in. */
    PillarScope findViewScope() {
        return permissionEvaluator.findPillarsWith(PermissionCode.PARTICIPANT_READ);
    }

    /** 404 unless the caller may view the referral. */
    void requireVisible(final Referral referral) {
        PillarScope scope = findViewScope();
        if (!scope.includes(referral.getFromPillarId()) && !scope.includes(referral.getToPillarId())) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
    }

    /** 403 unless the caller may refer participants out of the pillar a request body names. */
    void requireToRefer(final int fromPillarId) {
        requireHeld(PermissionCode.PARTICIPANT_WRITE, fromPillarId);
    }

    /** 404 unless the caller sees the referral; 403 unless they hold {@code code} for the side that makes this change. */
    void requireToChange(final Referral referral, final PermissionCode code, final int pillarId) {
        requireVisible(referral);
        requireHeld(code, pillarId);
    }

    private void requireHeld(final PermissionCode code, final int pillarId) {
        if (!permissionEvaluator.holds(code, pillarId)) {
            throw new ForbiddenException(UserMessages.NO_PERMISSION);
        }
    }
}
