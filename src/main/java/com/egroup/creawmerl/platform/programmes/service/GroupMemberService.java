package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.ProgrammeGroupMapper;
import com.egroup.creawmerl.platform.programmes.repository.ProgrammeGroupMemberRepository;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class GroupMemberService {
    private final ProgrammeAccess access;
    private final ProgrammeGroupMemberRepository members;
    private final ParticipantDirectoryService participants;
    private final ProgrammeGroupMapper mapper;

    @Transactional
    @Auditable(payloadIndex = 2)
    public GroupMemberResponseDto addMember(final String pillar, final int groupId, final GroupMemberRequestDto dto) {
        access.group(pillar, groupId, PermissionCode.PARTICIPANT_UPDATE, true);
        if (dto.getParticipantId() != null) {
            if (!participants.isActiveParticipant(dto.getParticipantId())) throw ValidationException.field("participantId", "Choose an active participant.");
            if (members.existsByGroupIdAndParticipantId(groupId, dto.getParticipantId())) {
                throw ValidationException.duplicate("participantId", "This participant already has membership history in this group.");
            }
        }
        var member = mapper.toNewMember(groupId, dto, dto.getJoinedOn());
        members.saveAndFlush(member);
        log.info("[PROGRAMME][GroupMember] member added: memberId={}, groupId={}, participantId={}", member.getId(), groupId, dto.getParticipantId());
        return mapper.toMemberDto(member);
    }

    @Transactional
    @Auditable(payloadIndex = 3)
    public GroupMemberResponseDto updateMember(final String pillar, final int groupId, final int memberId, final UpdateGroupMemberDto dto) {
        access.group(pillar, groupId, PermissionCode.PARTICIPANT_UPDATE, true);
        var member = members.findById(memberId).filter(x -> !x.isDeleted() && x.getGroupId() == groupId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (dto.getLeftOn() != null && member.getJoinedOn() != null && dto.getLeftOn().isBefore(member.getJoinedOn())) {
            throw ValidationException.field("leftOn", "Leaving date cannot precede joining date.");
        }
        if (dto.getName() != null) member.setMemberName(dto.getName().trim());
        if (dto.getLeftOn() != null) member.setLeftOn(dto.getLeftOn());
        members.saveAndFlush(member);
        log.info("[PROGRAMME][GroupMember] member updated: memberId={}, groupId={}, left={}", memberId, groupId, member.getLeftOn() != null);
        return mapper.toMemberDto(member);
    }
}
