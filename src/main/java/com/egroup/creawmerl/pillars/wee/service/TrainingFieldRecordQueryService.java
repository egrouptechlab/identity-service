package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingAttendanceMapper;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingEnrollmentMapper;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingAttendance;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.pillars.wee.repository.TrainingAttendanceRepository;
import com.egroup.creawmerl.pillars.wee.repository.TrainingEnrollmentRepository;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Objects;

/**
 * A participant's WEE training placements and attendance as field records, for the app's record history.
 * {@code occurredAt} isn't stored, so it is {@code null} here.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TrainingFieldRecordQueryService {

    private final WeeEnrollmentAccess access;
    private final TrainingEnrollmentRepository placementRepository;
    private final TrainingAttendanceRepository attendanceRepository;
    private final PartnerInstitutionService institutionService;
    private final AuditLogService auditLogService;
    private final TrainingEnrollmentMapper placementMapper;
    private final TrainingAttendanceMapper attendanceMapper;
    private final TrainingFieldRecordMapper recordMapper;

    /** A page of the enrolment's placements, in id order. */
    public PaginatedResponseDto<WeeFieldRecordResponseDto> listPlacements(final int participantId, final String pillar, final PagedFiltersDto paging) {
        int enrollmentId = access.requireParticipantWEEEnrollment(participantId, pillar).id();
        Page<TrainingEnrollment> page = placementRepository.findByEnrollmentIdAndDeletedFalse(enrollmentId, paging.toPageable());
        // Institution names and authors are looked up once for the whole page.
        Map<Integer, String> institutionNames = institutionService.findNames(
                page.getContent().stream().map(TrainingEnrollment::getPartnerInstitutionId).filter(Objects::nonNull).toList());
        Map<Integer, AuditLogResponseDto> creationLogs = auditLogService.findCreationLogs(TrainingEnrollment.TABLE,
                page.getContent().stream().map(TrainingEnrollment::getId).toList());
        return PaginatedResponseDto.from(page, placement -> recordMapper.toPlacementRecord(
                placementMapper.toDto(placement, institutionName(placement, institutionNames)), placement.getClientId(), null,
                creationLogs.get(placement.getId())));
    }

    /** A page of the attendance of the enrolment's placements, in id order. */
    public PaginatedResponseDto<WeeFieldRecordResponseDto> listAttendance(final int participantId, final String pillar, final PagedFiltersDto paging) {
        int enrollmentId = access.requireParticipantWEEEnrollment(participantId, pillar).id();
        Page<TrainingAttendance> page = attendanceRepository.findByEnrollmentId(enrollmentId, paging.toPageable());
        Map<Integer, AuditLogResponseDto> creationLogs = auditLogService.findCreationLogs(TrainingAttendance.TABLE,
                page.getContent().stream().map(TrainingAttendance::getId).toList());
        return PaginatedResponseDto.from(page, attendance -> recordMapper.toAttendanceRecord(
                attendanceMapper.toDto(attendance), null, creationLogs.get(attendance.getId())));
    }

    /** The typed institution name, or the linked partner institution's. */
    private static String institutionName(final TrainingEnrollment placement, final Map<Integer, String> institutionNames) {
        return placement.getInstitutionName() != null ? placement.getInstitutionName() : institutionNames.get(placement.getPartnerInstitutionId());
    }
}
