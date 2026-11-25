package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * The checks grant routes share. Every grant belongs to WEE, so the route has already checked the
 * area code for WEE; what's left is a sign-off code the route can't name (decline, send back, the
 * award) and the rule that one person never signs two steps of the same application.
 */
@Component
@RequiredArgsConstructor
public class GrantAccess {

    static final String WEE = "WEE";

    private final PillarService pillarService;
    private final PermissionEvaluator permissionEvaluator;

    /** The WEE pillar's id; 404 when it isn't active. */
    int findWeePillarId() {
        return pillarService.findActivePillarId(WEE).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** 403 unless the caller holds this sign-off code for WEE. */
    void requireStep(final PermissionCode code) {
        if (!permissionEvaluator.holds(code, findWeePillarId())) {
            throw new ForbiddenException(UserMessages.NO_PERMISSION);
        }
    }

    /** 403 when the caller signed an earlier step of the application. */
    void requireNotSignedBefore(final String message, final Integer... signers) {
        int callerId = CurrentUser.requireId();
        for (Integer signer : signers) {
            if (Objects.equals(signer, callerId)) {
                throw new ForbiddenException(message);
            }
        }
    }
}
