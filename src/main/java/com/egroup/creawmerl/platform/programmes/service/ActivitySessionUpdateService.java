package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.ActivitySessionMapper;
import com.egroup.creawmerl.platform.programmes.repository.ActivitySessionRepository;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivitySessionUpdateService {
    private final ActivitySessionAccess access;
    private final ActivitySessionRepository sessions;
    private final ActivitySessionRules rules;
    private final ActivitySessionMapper mapper;
    private final ActivitySessionQueryService queries;

    @Transactional
    @Auditable(payloadIndex = 2)
    public ActivitySessionResponseDto updateSession(final String pillar, final int id, final UpdateActivitySessionDto dto) {
        var row = access.require(pillar, id, PermissionCode.RECORD_UPDATE, true);
        if (row.isDeleted()) throw new NotFoundException(UserMessages.NOT_FOUND);
        boolean typeChanged = dto.getActivityTypeId() != null && !Objects.equals(row.getActivityTypeId(), dto.getActivityTypeId());
        boolean topicChanged = dto.getActivityTopicId() != null && !Objects.equals(row.getActivityTopicId(), dto.getActivityTopicId());
        mapper.apply(row, dto);
        rules.requireSelections(row, typeChanged, topicChanged);
        if (dto.getFacilitatorUserId() != null || dto.getFacilitatorProfessionalId() != null) rules.requireFacilitator(row);
        sessions.saveAndFlush(row);
        log.info("[PROGRAMME][Session] activity session updated: sessionId={}", id);
        return queries.toDto(row);
    }

    @Transactional
    @Auditable(payloadIndex = -1)
    public ActivitySessionResponseDto deleteSession(final String pillar, final int id) {
        return setDeleted(pillar, id, true);
    }

    @Transactional
    @Auditable(payloadIndex = -1)
    public ActivitySessionResponseDto restoreSession(final String pillar, final int id) {
        return setDeleted(pillar, id, false);
    }

    private ActivitySessionResponseDto setDeleted(final String pillar, final int id, final boolean deleted) {
        var row = access.require(pillar, id, PermissionCode.RECORD_DELETE, true);
        row.setDeleted(deleted);
        sessions.saveAndFlush(row);
        log.info("[PROGRAMME][Session] activity session {}: sessionId={}", deleted ? "deleted" : "restored", id);
        return queries.toDto(row);
    }
}
