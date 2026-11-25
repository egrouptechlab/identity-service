package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.ProgrammeGroupMapper;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class GroupIntakeService {
    private final ProgrammeAccess access;
    private final ProgrammeGroupRepository groups;
    private final ProgrammeGroupMemberRepository members;
    private final ParticipantDirectoryService participants;
    private final LocationService locations;
    private final ProgrammeOptions options;
    private final ProgrammeGroupMapper mapper;
    private final GroupQueryService queries;

    @Transactional
    @Auditable(payloadIndex = 1)
    public ProgrammeGroupResultDto submitGroup(final String pillar, final CreateProgrammeGroupDto dto) {
        int pillarId = access.requireNew(pillar, PermissionCode.PARTICIPANT_WRITE);
        var replay = groups.findByClientId(dto.getClientId().toString());
        if (replay.isPresent()) {
            log.debug("[PROGRAMME][Group] replayed field group, returning the earlier one: groupId={}", replay.get().getId());
            if (replay.get().getPillarId() != pillarId || replay.get().isDeleted()) {
                throw ValidationException.duplicate("clientId", "This identifier belongs to another group.");
            }
            return mapper.toResult(queries.toDto(replay.get(), true), false);
        }
        String code = access.pillarCode(pillarId);
        if (!Set.of("SRHR", "WEE").contains(code)) throw ValidationException.field("pillar", "Groups belong to SRHR or WEE.");
        options.requireOption(ProgrammeOptions.groupTypeList(code), dto.getTypeCode(), null, "typeCode");
        if (dto.getWardId() != null && !locations.isWardActive(dto.getWardId())) {
            throw ValidationException.field("wardId", "Choose an active ward.");
        }
        validateMembers(dto);
        var group = mapper.toNewGroup(pillarId, dto, CurrentUser.requireId());
        groups.saveAndFlush(group);
        String groupCode = "GRP-" + (1000L + group.getId());
        groups.assignGroupCode(group.getId(), groupCode);
        group.setGroupCode(groupCode);
        var joined = dto.getSubmittedAt().atZone(ZoneOffset.UTC).toLocalDate();
        members.saveAll(dto.getMembers().stream().map(member -> mapper.toNewMember(group.getId(), member, joined)).toList());
        log.info("[PROGRAMME][Group] group submitted: groupId={}, groupCode={}, pillarId={}, members={}", group.getId(), groupCode, pillarId, dto.getMembers().size());
        return mapper.toResult(queries.toDto(group, true), true);
    }

    private void validateMembers(final CreateProgrammeGroupDto dto) {
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < dto.getMembers().size(); i++) {
            Integer id = dto.getMembers().get(i).getParticipantId();
            if (id == null) continue;
            String field = "members[" + i + "].participantId";
            if (!seen.add(id)) throw ValidationException.duplicate(field, "A participant can appear only once.");
            if (!participants.isActiveParticipant(id)) throw ValidationException.field(field, "Choose an active participant.");
        }
    }
}
