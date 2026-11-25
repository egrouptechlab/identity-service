package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.shared.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class GroupActivityRules {
    private final ProgrammeAccess access;

    public void requirePillar(final ProgrammeGroup group, final String pillar) {
        if (!pillar.equals(access.pillarCode(group.getPillarId()))) {
            throw ValidationException.field("groupId", "Choose a group in " + pillar + ".");
        }
    }

    public void requireApproved(final ProgrammeGroup group) {
        if (!group.isActive() || group.getApprovalStatus() != GroupApprovalStatus.APPROVED) {
            throw new ValidationException(ErrorCode.GROUP_NOT_APPROVED, "This group must be active and approved before recording activities.", List.of());
        }
    }

    public void requireReplay(final ActivitySession row, final int groupId, final boolean wee) {
        if (!Objects.equals(row.getGroupId(), groupId) || (row.getTrainingModuleCode() != null) != wee) {
            throw ValidationException.duplicate("clientId", "This identifier belongs to another capture.");
        }
    }

    public void recordActivity(final ProgrammeGroup group, final Instant occurredAt) {
        if (group.getLastActivityAt() == null || occurredAt.isAfter(group.getLastActivityAt())) {
            group.setLastActivityAt(occurredAt);
        }
    }
}
