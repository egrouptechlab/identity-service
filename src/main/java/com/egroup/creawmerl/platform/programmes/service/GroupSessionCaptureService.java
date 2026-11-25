package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.GroupActivityMapper;
import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class GroupSessionCaptureService {
    private final ProgrammeAccess access;
    private final GroupActivityRules groupRules;
    private final ActivitySessionRules sessionRules;
    private final ActivitySessionRepository sessions;
    private final ActivityTypeRepository types;
    private final ActivityTopicRepository topics;
    private final ProgrammeGroupRepository groups;
    private final ActivityAttendanceRepository attendance;
    private final GroupActivityMapper mapper;
    private final GroupActivityQueryService queries;
    private final DocumentCaptureService documents;
    private final ProgrammeOptions options;

    @Transactional
    @Auditable(payloadIndex = 1)
    public GroupActivityResultDto<SrhrGroupSessionAnswersDto> captureSrhrSession(final int groupId, final SrhrGroupSessionRequestDto dto) {
        var group = access.group(groupId, PermissionCode.RECORD_WRITE, true);
        groupRules.requirePillar(group, "SRHR");
        var replay = sessions.findByClientId(dto.getClientId().toString());
        if (replay.isPresent()) {
            log.debug("[PROGRAMME][GroupSession] replayed SRHR group session, returning the earlier one: sessionId={}", replay.get().getId());
            groupRules.requireReplay(replay.get(), groupId, false);
            return mapper.toResult(queries.srhrRecord(replay.get()), false);
        }
        requireNewCapture(group, dto.getClientId().toString());
        var answers = dto.getAnswers();
        var type = types.findByPillarIdAndCode(group.getPillarId(), answers.getActivityType()).filter(ActivityType::isActive)
                .orElseThrow(() -> ValidationException.field("answers.activityType", "Choose an active SRHR activity type."));
        Integer topicId = answers.getTopicArea() == null ? null : topics.findByActivityTypeIdAndCode(type.getId(), answers.getTopicArea())
                .filter(ActivityTopic::isActive).map(ActivityTopic::getId)
                .orElseThrow(() -> ValidationException.field("answers.topicArea", "Choose an active topic under this activity type."));
        var row = mapper.toSrhrSession(group, dto, type.getId(), topicId);
        saveCapture(group, row, "SRHR_GROUP_SESSION", dto.getDocuments(), dto.getOccurredAt());
        return mapper.toResult(queries.srhrRecord(row), true);
    }

    @Transactional
    @Auditable(payloadIndex = 1)
    public GroupActivityResultDto<WeeGroupTrainingSessionAnswersDto> captureWeeSession(final int groupId, final WeeGroupTrainingSessionRequestDto dto) {
        var group = access.group(groupId, PermissionCode.RECORD_WRITE, true);
        groupRules.requirePillar(group, "WEE");
        var replay = sessions.findByClientId(dto.getClientId().toString());
        if (replay.isPresent()) {
            log.debug("[PROGRAMME][GroupSession] replayed WEE group session, returning the earlier one: sessionId={}", replay.get().getId());
            groupRules.requireReplay(replay.get(), groupId, true);
            return mapper.toResult(queries.weeRecord(replay.get()), false);
        }
        requireNewCapture(group, dto.getClientId().toString());
        var row = mapper.toWeeSession(group, dto);
        var answers = dto.getAnswers();
        options.requireOption("WEE_TRAINING_MODULE", answers.getTrainingModule(), null, "answers.trainingModule");
        options.requireOption("WEE_TRAINING_TOPIC", answers.getTopic(), answers.getTrainingModule(), "answers.topic");
        if (answers.getDuration() != null) options.requireOption("SESSION_DURATION", answers.getDuration(), null, "answers.duration");
        saveCapture(group, row, "WEE_TRAINING_SESSION", dto.getDocuments(), dto.getOccurredAt());
        return mapper.toResult(queries.weeRecord(row), true);
    }

    private void requireNewCapture(final ProgrammeGroup group, final String clientId) {
        if (!attendance.findBySourceClientIdOrderById(clientId).isEmpty()) {
            throw ValidationException.duplicate("clientId", "This identifier already belongs to an attendance sheet.");
        }
        groupRules.requireApproved(group);
    }

    private void saveCapture(final ProgrammeGroup group, final ActivitySession row, final String formCode,
                             final List<FieldDocumentRequestDto> entries, final Instant occurredAt) {
        sessionRules.requireFacilitator(row);
        sessions.saveAndFlush(row);
        log.info("[PROGRAMME][GroupSession] group session captured: sessionId={}, groupId={}, formCode={}", row.getId(), group.getId(), formCode);
        documents.attachFieldDocuments(new DocumentOwnerDto(DocumentOwnerType.ACTIVITY_SESSION, row.getId(), null),
                formCode, group.getPillarId(), entries == null ? List.of() : entries);
        groupRules.recordActivity(group, occurredAt);
        groups.saveAndFlush(group);
    }
}
