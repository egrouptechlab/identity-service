package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.ProgrammeGroupMapper;
import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroup;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GroupQueryService {
    private final ProgrammeAccess access;
    private final ProgrammeGroupRepository groups;
    private final ProgrammeGroupMemberRepository members;
    private final ActivitySessionRepository sessions;
    private final ProgrammeGroupMapper mapper;

    public PaginatedResponseDto<ProgrammeGroupResponseDto> listGroups(final String pillar, final GroupFiltersDto filters) {
        int pillarId = access.pillar(pillar);
        access.require(pillarId, PermissionCode.PARTICIPANT_READ);
        return PaginatedResponseDto.from(groups.findWithFilters(pillarId, filters, filters.toPageable()), group -> toDto(group, false));
    }

    public ProgrammeGroupResponseDto getGroup(final int id) {
        return toDto(access.group(id, PermissionCode.PARTICIPANT_READ, false), true);
    }

    public ProgrammeGroupResponseDto getGroup(final String pillar, final int id) {
        return toDto(access.group(pillar, id, PermissionCode.PARTICIPANT_READ, false), true);
    }

    public ProgrammeGroupResponseDto toDto(final ProgrammeGroup group, final boolean includeMembers) {
        var rows = includeMembers ? members.findByGroupIdAndDeletedFalseOrderById(group.getId()).stream()
                .filter(row -> row.isActive() && row.getLeftOn() == null).map(mapper::toMemberDto).toList() : null;
        return mapper.toDto(group, rows, members.countCurrentMembers(group.getId()),
                sessions.countByGroupIdAndDeletedFalse(group.getId()));
    }
}
