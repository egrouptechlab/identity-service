package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.ActivitySessionMapper;
import com.egroup.creawmerl.platform.programmes.repository.ActivitySessionRepository;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivitySessionIntakeService {
    private final ProgrammeAccess access;
    private final ActivitySessionRepository sessions;
    private final ActivitySessionMapper mapper;
    private final ActivitySessionRules rules;
    private final ActivitySessionQueryService queries;

    @Transactional
    @Auditable(payloadIndex = 1)
    public ActivitySessionResponseDto createSession(final String pillar, final CreateActivitySessionDto dto) {
        int pillarId = access.requireNew(pillar, PermissionCode.RECORD_WRITE);
        var row = mapper.toNewSession(pillarId, dto);
        rules.requireEnrollment(pillarId, row.getEnrollmentId());
        rules.requireSelections(row, true, true);
        rules.requireFacilitator(row);
        sessions.saveAndFlush(row);
        log.info("[PROGRAMME][Session] activity session created: sessionId={}, pillarId={}, enrollmentId={}, groupId={}, activityTypeId={}", row.getId(), pillarId, row.getEnrollmentId(), row.getGroupId(), row.getActivityTypeId());
        return queries.toDto(row);
    }
}
