package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroup;
import com.egroup.creawmerl.platform.programmes.repository.ProgrammeGroupRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProgrammeAccess {
    private final PillarService pillars;
    private final PermissionEvaluator permissions;
    private final ProgrammeGroupRepository groups;

    public int pillar(final String pillar) {
        return pillars.findActivePillarId(pillar).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    public String pillarCode(final int pillarId) { return pillars.findCodesById().get(pillarId); }

    public int requireNew(final String pillar, final PermissionCode permission) {
        int id = pillar(pillar);
        if (!permissions.holds(permission, id)) throw new ForbiddenException(UserMessages.NO_PERMISSION);
        return id;
    }

    public void require(final int pillarId, final PermissionCode permission) { permissions.require(permission, pillarId); }

    public ProgrammeGroup group(final int id, final PermissionCode permission, final boolean lock) {
        var group = (lock ? groups.findLockedById(id) : groups.findById(id).filter(x -> !x.isDeleted()))
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        require(group.getPillarId(), permission);
        return group;
    }

    public ProgrammeGroup group(final String pillar, final int id, final PermissionCode permission, final boolean lock) {
        var group = group(id, permission, lock);
        if (group.getPillarId() != pillar(pillar)) throw new NotFoundException(UserMessages.NOT_FOUND);
        return group;
    }
}
