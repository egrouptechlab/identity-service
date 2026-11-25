package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.BdsMapper;
import com.egroup.creawmerl.pillars.wee.mapper.BdsVisitFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.mapper.GraduationFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.model.GraduationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeBdsVisit;
import com.egroup.creawmerl.pillars.wee.model.WeeGraduation;
import com.egroup.creawmerl.pillars.wee.repository.WeeBdsVisitRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGraduationRepository;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * A participant's WEE BDS visits and graduation as field records, for the app's record history.
 * {@code occurredAt} isn't stored, so it is {@code null} here.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BdsFieldRecordQueryService {

    private final WeeEnrollmentAccess access;
    private final WeeBdsVisitRepository visitRepository;
    private final WeeGraduationRepository graduationRepository;
    private final DocumentQueryService documentQueryService;
    private final AuditLogService auditLogService;
    private final BdsMapper bdsMapper;
    private final BdsVisitFieldRecordMapper visitRecordMapper;
    private final GraduationFieldRecordMapper graduationRecordMapper;

    /** A page of the enrolment's visits, in id order. */
    public PaginatedResponseDto<WeeFieldRecordResponseDto> listVisits(final int participantId, final String pillar, final PagedFiltersDto paging) {
        int enrollmentId = access.requireParticipantWEEEnrollment(participantId, pillar).id();
        Page<WeeBdsVisit> page = visitRepository.findByEnrollmentIdAndDeletedFalse(enrollmentId, paging.toPageable());
        Map<Integer, AuditLogResponseDto> creationLogs = auditLogService.findCreationLogs(WeeBdsVisit.TABLE,
                page.getContent().stream().map(WeeBdsVisit::getId).toList());
        return PaginatedResponseDto.from(page, visit -> visitRecordMapper.toRecord(bdsMapper.toVisitResult(visit, false), null,
                creationLogs.get(visit.getId())));
    }

    /** The enrolment's graduation form, once filled in ({@code GRADUATED}): at most one record. */
    public PaginatedResponseDto<WeeFieldRecordResponseDto> listGraduations(final int participantId, final String pillar, final PagedFiltersDto paging) {
        int enrollmentId = access.requireParticipantWEEEnrollment(participantId, pillar).id();
        List<WeeFieldRecordResponseDto> records = graduationRepository.findByEnrollmentId(enrollmentId)
                .filter(graduation -> !graduation.isDeleted() && graduation.getGraduationStatus() == GraduationStatus.GRADUATED)
                .map(graduation -> toGraduationRecord(graduation, participantId))
                .stream().toList();
        return PaginatedResponseDto.of(records, paging.getPage(), paging.getPageSize());
    }

    /** One graduation at most, so its documents and author are read directly rather than batched. */
    private WeeFieldRecordResponseDto toGraduationRecord(final WeeGraduation graduation, final int participantId) {
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.GRADUATION, graduation.getId(), participantId);
        AuditLogResponseDto creationLog = auditLogService.findCreationLogs(WeeGraduation.TABLE, List.of(graduation.getId())).get(graduation.getId());
        return graduationRecordMapper.toRecord(bdsMapper.toGraduationResult(graduation, documentQueryService.listDocuments(owner, null), false),
                null, creationLog);
    }
}
