package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalQueryService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.ActivitySessionMapper;
import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ActivitySessionQueryService {
    private final ProgrammeAccess access;
    private final ActivitySessionAccess sessionAccess;
    private final ActivitySessionRepository sessions;
    private final ActivityTypeRepository types;
    private final ActivityTopicRepository topics;
    private final ActivityAttendanceRepository attendance;
    private final UserDirectoryService users;
    private final PartnerProfessionalQueryService professionals;
    private final ActivitySessionMapper mapper;

    public PaginatedResponseDto<ActivitySessionResponseDto> listSessions(final String pillar, final SessionFiltersDto filters) {
        int pillarId = access.pillar(pillar);
        access.require(pillarId, PermissionCode.RECORD_READ);
        return PaginatedResponseDto.from(sessions.findWithFilters(pillarId, filters, filters.toPageable()), this::toDto);
    }

    public ActivitySessionResponseDto getSession(final String pillar, final int id) {
        var row = sessionAccess.require(pillar, id, PermissionCode.RECORD_READ, false);
        if (row.isDeleted()) throw new NotFoundException(UserMessages.NOT_FOUND);
        return toDto(row);
    }

    public ActivitySessionResponseDto toDto(final ActivitySession row) {
        String type = row.getActivityTypeId() == null ? null : types.findById(row.getActivityTypeId()).map(ActivityType::getName).orElse(null);
        String topic = row.getActivityTopicId() == null ? null : topics.findById(row.getActivityTopicId()).map(ActivityTopic::getName).orElse(null);
        String facilitator = row.getFacilitatorUserId() != null ? users.findFullNames(List.of(row.getFacilitatorUserId())).get(row.getFacilitatorUserId())
                : row.getFacilitatorProfessionalId() != null ? professionals.findNames(List.of(row.getFacilitatorProfessionalId())).get(row.getFacilitatorProfessionalId()) : null;
        return mapper.toDto(row, type, topic, facilitator, attendance.countBySessionIdAndDeletedFalse(row.getId()));
    }
}
