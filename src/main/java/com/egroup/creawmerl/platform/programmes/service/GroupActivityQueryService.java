package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalQueryService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.mapper.GroupActivityMapper;
import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GroupActivityQueryService {
    private final ProgrammeAccess access;
    private final ActivitySessionRepository sessions;
    private final ActivityAttendanceRepository attendance;
    private final ProgrammeGroupMemberRepository members;
    private final ActivityTypeRepository types;
    private final ActivityTopicRepository topics;
    private final UserDirectoryService users;
    private final PartnerProfessionalQueryService professionals;
    private final DocumentQueryService documents;
    private final AuditLogService audit;
    private final GroupActivityMapper mapper;

    public PaginatedResponseDto<GroupActivityRecordDto<?>> listRecords(final int groupId, final GroupActivityFiltersDto filters) {
        access.group(groupId, PermissionCode.RECORD_READ, false);
        var page = sessions.findGroupRecords(groupId, filters.getFormCode(),
                PageRequest.of(filters.getPage() - 1, filters.getPageSize()));
        return PaginatedResponseDto.from(page, index -> {
            var session = sessions.findById(index.getSessionId()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
            return switch (index.getFormCode()) {
                case "SRHR_GROUP_SESSION" -> srhrRecord(session);
                case "WEE_TRAINING_SESSION" -> weeRecord(session);
                case "GROUP_ATTENDANCE" -> attendanceRecord(session, attendance.findBySourceClientIdOrderById(index.getClientId()));
                default -> {
                    log.error("[PROGRAMME][GroupActivity] stored group record has a form code with no reader: groupId={}, sessionId={}, formCode={}",
                            groupId, session.getId(), index.getFormCode());
                    throw new IllegalStateException("Unsupported stored group activity.");
                }
            };
        });
    }

    public GroupActivityRecordDto<SrhrGroupSessionAnswersDto> srhrRecord(final ActivitySession row) {
        String type = row.getActivityTypeId() == null ? null : types.findById(row.getActivityTypeId()).map(ActivityType::getCode).orElse(null);
        String topic = row.getActivityTopicId() == null ? null : topics.findById(row.getActivityTopicId()).map(ActivityTopic::getCode).orElse(null);
        return mapper.toRecord(row.getId(), "SRHR_GROUP_SESSION", row.getClientId(),
                mapper.toSrhrAnswers(row, type, topic, facilitatorName(row)),
                documents.listDocuments(new DocumentOwnerDto(DocumentOwnerType.ACTIVITY_SESSION, row.getId(), null), row.getPillarId()),
                row, creationLog(ActivitySession.TABLE, row.getId()));
    }

    public GroupActivityRecordDto<WeeGroupTrainingSessionAnswersDto> weeRecord(final ActivitySession row) {
        return mapper.toRecord(row.getId(), "WEE_TRAINING_SESSION", row.getClientId(),
                mapper.toWeeAnswers(row, facilitatorName(row)),
                documents.listDocuments(new DocumentOwnerDto(DocumentOwnerType.ACTIVITY_SESSION, row.getId(), null), row.getPillarId()),
                row, creationLog(ActivitySession.TABLE, row.getId()));
    }

    public GroupActivityRecordDto<GroupAttendanceAnswersDto> attendanceRecord(final ActivitySession session, final List<ActivityAttendance> rows) {
        var first = rows.getFirst();
        int memberCount = Math.toIntExact(members.countCurrentMembers(session.getGroupId()));
        return mapper.toRecord(session.getId(), "GROUP_ATTENDANCE", first.getSourceClientId(),
                mapper.toAttendanceAnswers(rows.stream().filter(x -> !x.isDeleted()).toList(), memberCount),
                documents.listDocuments(new DocumentOwnerDto(DocumentOwnerType.ACTIVITY_ATTENDANCE, first.getId(), null), session.getPillarId()),
                first, creationLog(ActivityAttendance.TABLE, first.getId()));
    }

    /** The row's CREATE audit entry, or {@code null} for seeded rows that have none, so one such row can't 404 the whole history. */
    private AuditLogResponseDto creationLog(final String table, final int id) {
        return audit.findCreationLogs(table, List.of(id)).get(id);
    }

    private String facilitatorName(final ActivitySession row) {
        return row.getFacilitatorUserId() != null ? users.findFullNames(List.of(row.getFacilitatorUserId())).get(row.getFacilitatorUserId())
                : row.getFacilitatorProfessionalId() != null ? professionals.findNames(List.of(row.getFacilitatorProfessionalId())).get(row.getFacilitatorProfessionalId()) : null;
    }
}
