package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The pillar checks for enrolment routes: the {@code :pillar} in a path (a code or an id) must name an
 * active pillar, which the route permission has already checked the caller for; a pillar sent in the
 * body is checked here.
 */
@Component
@RequiredArgsConstructor
class EnrollmentAccess {

    private final PillarService pillarService;
    private final PermissionEvaluator permissionEvaluator;

    /** The id of the active pillar a route names; 404 for an unknown or inactive pillar. */
    int requirePillar(final String pillar) {
        return pillarService.findActivePillarId(pillar).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** The pillars the caller holds {@code code} for. */
    PillarScope findPillarsWith(final PermissionCode code) {
        return permissionEvaluator.findPillarsWith(code);
    }

    /** The code for an existing row's pillar: 403 when held nowhere, 404 when only for other pillars. */
    void require(final PermissionCode code, final int pillarId) {
        permissionEvaluator.require(code, pillarId);
    }

    /** 403 unless the caller may enrol participants in the pillar a request body names. */
    void requireToEnrol(final int pillarId) {
        if (!permissionEvaluator.holds(PermissionCode.PARTICIPANT_WRITE, pillarId)) {
            throw new ForbiddenException(UserMessages.NO_PERMISSION);
        }
    }
}
