package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationMapper;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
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

/** A participant's WEE grant applications as field records, with their documents, for the app's record history. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GrantFieldRecordQueryService {

    private final WeeEnrollmentAccess access;
    private final WeeGrantApplicationRepository applicationRepository;
    private final DocumentQueryService documentQueryService;
    private final AuditLogService auditLogService;
    private final GrantApplicationMapper applicationMapper;
    private final GrantApplicationFieldRecordMapper recordMapper;

    /** A page of the enrolment's applications, in id order; {@code occurredAt} isn't stored, so it is {@code null}. */
    public PaginatedResponseDto<WeeFieldRecordResponseDto> listApplications(final int participantId, final String pillar, final PagedFiltersDto paging) {
        int enrollmentId = access.requireParticipantWEEEnrollment(participantId, pillar).id();
        Page<WeeGrantApplication> page = applicationRepository.findByEnrollmentIdAndDeletedFalse(enrollmentId, paging.toPageable());
        List<Integer> applicationIds = page.getContent().stream().map(WeeGrantApplication::getId).toList();
        // Documents and authors are loaded once for the whole page, not once per application.
        Map<Integer, List<DocumentResponseDto>> documents = documentQueryService.listDocumentsByOwner(DocumentOwnerType.GRANT_APPLICATION, applicationIds);
        Map<Integer, AuditLogResponseDto> creationLogs = auditLogService.findCreationLogs(WeeGrantApplication.TABLE, applicationIds);
        return PaginatedResponseDto.from(page, application -> recordMapper.toRecord(
                applicationMapper.toFieldRecordCaptureResult(application, documents.getOrDefault(application.getId(), List.of()), false),
                null, creationLogs.get(application.getId())));
    }
}
