package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.model.GroupApprovalStatus;
import com.egroup.creawmerl.platform.programmes.repository.ProgrammeGroupRepository;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class GroupApprovalService {
    private final ProgrammeAccess access;
    private final ProgrammeGroupRepository groups;
    private final GroupQueryService queries;
    private final Clock clock;

    @Transactional
    @Auditable(payloadIndex = -1)
    public ProgrammeGroupResponseDto approve(final String pillar, final int id) {
        return decide(pillar, id, null);
    }

    @Transactional
    @Auditable(payloadIndex = 2)
    public ProgrammeGroupResponseDto reject(final String pillar, final int id, final GroupRejectionDto dto) {
        return decide(pillar, id, dto.getReason().trim());
    }

    private ProgrammeGroupResponseDto decide(final String pillar, final int id, final String reason) {
        var group = access.group(pillar, id, PermissionCode.GROUP_APPROVE, true);
        if (Objects.equals(group.getSubmittedBy(), CurrentUser.requireId())) {
            throw new ForbiddenException("Another staff member must review this group.");
        }
        if (group.getApprovalStatus() != GroupApprovalStatus.PENDING) {
            throw ValidationException.field("approvalStatus", "This group has already been reviewed.");
        }
        group.setApprovalStatus(reason == null ? GroupApprovalStatus.APPROVED : GroupApprovalStatus.REJECTED);
        group.setApprovedBy(CurrentUser.requireId());
        group.setApprovedAt(clock.instant());
        group.setRejectionReason(reason);
        groups.saveAndFlush(group);
        log.info("[PROGRAMME][Group] group reviewed: groupId={}, approvalStatus={}", id, group.getApprovalStatus());
        return queries.toDto(group, true);
    }
}
