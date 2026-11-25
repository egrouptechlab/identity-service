package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.programmes.model.ActivitySession;
import com.egroup.creawmerl.platform.programmes.repository.ActivitySessionRepository;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ActivitySessionAccess {
    private final ActivitySessionRepository sessions;
    private final ProgrammeAccess access;
    private final GroupActivityRules groupRules;

    public ActivitySession require(final String pillar, final int id, final PermissionCode permission, final boolean lock) {
        var session = load(id, permission, lock);
        if (session.getPillarId() != access.pillar(pillar)) throw new NotFoundException(UserMessages.NOT_FOUND);
        return session;
    }

    public ActivitySession load(final int id, final PermissionCode permission, final boolean lock) {
        var session = sessions.findById(id).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        access.require(session.getPillarId(), permission);
        // All writers acquire the group before the session, including portal attendance changes.
        if (lock) {
            if (session.getGroupId() != null) {
                var group = access.group(session.getGroupId(), permission, true);
                if (permission == PermissionCode.RECORD_WRITE) groupRules.requireApproved(group);
            }
            session = sessions.findLockedById(id).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        }
        return session;
    }
}
