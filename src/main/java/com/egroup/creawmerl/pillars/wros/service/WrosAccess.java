package com.egroup.creawmerl.pillars.wros.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Narrows assessment routes, which have no pillar in their path, to the WROs pillar. */
@Service
@RequiredArgsConstructor
public class WrosAccess {

    private static final String WROS_PILLAR = "WROS";

    private final PillarService pillarService;
    private final PermissionEvaluator permissionEvaluator;

    @Transactional(readOnly = true)
    public int require(final PermissionCode code) {
        int pillarId = pillarService.findActivePillarId(WROS_PILLAR)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (!permissionEvaluator.holds(code, pillarId)) {
            throw new ForbiddenException(UserMessages.NO_PERMISSION);
        }
        return pillarId;
    }

    /** Existing assessments in an inaccessible pillar are indistinguishable from missing rows. */
    public int requireRow(final PermissionCode code) {
        int pillarId = pillarService.findActivePillarId(WROS_PILLAR)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (!permissionEvaluator.holds(code, pillarId)) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        return pillarId;
    }

    public boolean canAccess(final PermissionCode code) {
        int pillarId = pillarService.findActivePillarId(WROS_PILLAR)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        PillarScope scope = permissionEvaluator.findPillarsWith(code);
        return scope.includes(pillarId);
    }

    public int findPillarId() {
        return pillarService.findActivePillarId(WROS_PILLAR)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }
}
