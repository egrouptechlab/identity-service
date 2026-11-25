package com.egroup.creawmerl.platform.programmes.mapper;

import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.model.*;
import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.util.List;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

@Component
public class ProgrammeGroupMapper {
    public ProgrammeGroup toNewGroup(final int pillarId, final CreateProgrammeGroupDto dto, final int submittedBy) {
        var group = new ProgrammeGroup();
        group.setPillarId(pillarId);
        group.setClientId(dto.getClientId().toString());
        group.setName(dto.getName().trim());
        group.setTypeCode(dto.getTypeCode());
        group.setWardId(dto.getWardId());
        group.setVenue(trimToNull(dto.getVenue()));
        group.setSubmittedBy(submittedBy);
        group.setSubmittedAt(dto.getSubmittedAt());
        return group;
    }

    public ProgrammeGroupMember toNewMember(final int groupId, final GroupMemberRequestDto dto, final LocalDate joinedOn) {
        var member = new ProgrammeGroupMember();
        member.setGroupId(groupId);
        member.setParticipantId(dto.getParticipantId());
        member.setMemberName(dto.getName().trim());
        member.setJoinedOn(joinedOn);
        return member;
    }

    public GroupMemberResponseDto toMemberDto(final ProgrammeGroupMember member) {
        return GroupMemberResponseDto.builder().id(member.getId()).name(member.getMemberName())
                .participantId(member.getParticipantId()).joinedOn(member.getJoinedOn()).leftOn(member.getLeftOn()).build();
    }

    public ProgrammeGroupResponseDto toDto(final ProgrammeGroup group, final List<GroupMemberResponseDto> members,
                                           final long memberCount, final long sessionCount) {
        return ProgrammeGroupResponseDto.builder().id(group.getId()).groupCode(group.getGroupCode()).clientId(group.getClientId())
                .pillarId(group.getPillarId()).name(group.getName()).typeCode(group.getTypeCode()).wardId(group.getWardId())
                .venue(group.getVenue()).approvalStatus(group.getApprovalStatus()).rejectionReason(group.getRejectionReason())
                .members(members).memberCount(memberCount).sessionCount(sessionCount)
                .createdAt(group.getCreatedAt()).lastActivityAt(group.getLastActivityAt()).build();
    }

    public ProgrammeGroupResultDto toResult(final ProgrammeGroupResponseDto group, final boolean created) {
        return ProgrammeGroupResultDto.builder().group(group).created(created).build();
    }
}
