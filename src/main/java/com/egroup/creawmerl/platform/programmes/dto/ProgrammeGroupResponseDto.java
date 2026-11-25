package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.platform.programmes.model.GroupApprovalStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;
import java.time.Instant;
import java.util.List;

@Getter
@Builder
public class ProgrammeGroupResponseDto {
    private final Integer id;
    private final String groupCode;
    private final String clientId;
    private final Integer pillarId;
    private final String name;
    private final String typeCode;
    private final Integer wardId;
    private final String venue;
    private final GroupApprovalStatus approvalStatus;
    private final String rejectionReason;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<GroupMemberResponseDto> members;
    private final long memberCount;
    private final long sessionCount;
    private final Instant createdAt;
    private final Instant lastActivityAt;
}
