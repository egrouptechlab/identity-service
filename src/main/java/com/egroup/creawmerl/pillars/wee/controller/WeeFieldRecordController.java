package com.egroup.creawmerl.pillars.wee.controller;

import com.egroup.creawmerl.pillars.wee.dto.BdsVisitRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.GraduationRequestDto;
import com.egroup.creawmerl.pillars.wee.mapper.BdsVisitFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.mapper.GraduationFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.service.BdsFieldRecordQueryService;
import com.egroup.creawmerl.pillars.wee.service.BdsVisitService;
import com.egroup.creawmerl.pillars.wee.service.GraduationFieldService;
import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationRequestDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.service.GrantFieldApplicationService;
import com.egroup.creawmerl.pillars.wee.service.GrantFieldRecordQueryService;
import com.egroup.creawmerl.pillars.wee.dto.TrainingPlacementRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingAttendanceRequestDto;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingAttendance;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.pillars.wee.service.TrainingFieldRecordQueryService;
import com.egroup.creawmerl.pillars.wee.service.TrainingFieldRecordService;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Typed WEE field captures and their history. New records return 201 and offline replays return 200; each
 * history list is a page of the participant's records of that form, in id order.
 */
@RestController
@RequestMapping("/field/participants/{participantId}/enrolments/{pillar}/records")
@RequiredArgsConstructor
public class WeeFieldRecordController {

    private final TrainingFieldRecordService fieldRecordService;
    private final TrainingFieldRecordMapper fieldRecordMapper;
    private final GrantFieldApplicationService grantApplicationService;
    private final BdsVisitService bdsVisitService;
    private final GraduationFieldService graduationService;
    private final GrantApplicationFieldRecordMapper applicationRecordMapper;
    private final BdsVisitFieldRecordMapper visitRecordMapper;
    private final GraduationFieldRecordMapper graduationRecordMapper;
    private final AuditLogService auditLogService;
    private final TrainingFieldRecordQueryService trainingRecordQueryService;
    private final GrantFieldRecordQueryService grantRecordQueryService;
    private final BdsFieldRecordQueryService bdsRecordQueryService;

    @GetMapping("/training-placements")
    public ResponseEntity<ResponseDto> listPlacements(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @ModelAttribute final PagedFiltersDto paging) {
        return ResponseUtils.ok(trainingRecordQueryService.listPlacements(participantId, pillar, paging));
    }

    @GetMapping("/training-attendance")
    public ResponseEntity<ResponseDto> listAttendance(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @ModelAttribute final PagedFiltersDto paging) {
        return ResponseUtils.ok(trainingRecordQueryService.listAttendance(participantId, pillar, paging));
    }

    @GetMapping("/grant-applications")
    public ResponseEntity<ResponseDto> listGrantApplications(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @ModelAttribute final PagedFiltersDto paging) {
        return ResponseUtils.ok(grantRecordQueryService.listApplications(participantId, pillar, paging));
    }

    @GetMapping("/bds-visits")
    public ResponseEntity<ResponseDto> listBdsVisits(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @ModelAttribute final PagedFiltersDto paging) {
        return ResponseUtils.ok(bdsRecordQueryService.listVisits(participantId, pillar, paging));
    }

    @GetMapping("/graduations")
    public ResponseEntity<ResponseDto> listGraduations(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @ModelAttribute final PagedFiltersDto paging) {
        return ResponseUtils.ok(bdsRecordQueryService.listGraduations(participantId, pillar, paging));
    }

    @PostMapping("/training-placements")
    public ResponseEntity<ResponseDto> recordPlacement(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @RequestBody final TrainingPlacementRequestDto body) {
        var result = fieldRecordService.recordPlacement(participantId, pillar, body);
        AuditLogResponseDto creationLog = auditLogService.getCreationLog(TrainingEnrollment.TABLE, result.placement().getId());
        return recordResponse(fieldRecordMapper.toPlacementRecord(result.placement(), body.getClientId().toString(), body.getOccurredAt(), creationLog), result.created());
    }

    @PostMapping("/training-attendance")
    public ResponseEntity<ResponseDto> recordAttendance(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @RequestBody final TrainingAttendanceRequestDto body) {
        var result = fieldRecordService.recordAttendance(participantId, pillar, body);
        AuditLogResponseDto creationLog = auditLogService.getCreationLog(TrainingAttendance.TABLE, result.attendance().getId());
        return recordResponse(fieldRecordMapper.toAttendanceRecord(result.attendance(), body.getOccurredAt(), creationLog), result.created());
    }

    @PostMapping("/grant-applications")
    public ResponseEntity<ResponseDto> recordGrantApplication(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @RequestBody final GrantApplicationRequestDto body) {
        var result = grantApplicationService.recordApplication(participantId, pillar, body);
        AuditLogResponseDto creationLog = auditLogService.getCreationLog(result.getTable(), result.getId());
        return recordResponse(applicationRecordMapper.toRecord(result, body.getOccurredAt(), creationLog), result.isCreated());
    }

    @PostMapping("/bds-visits")
    public ResponseEntity<ResponseDto> recordBdsVisit(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @RequestBody final BdsVisitRequestDto body) {
        var result = bdsVisitService.recordVisit(participantId, pillar, body);
        AuditLogResponseDto creationLog = auditLogService.getCreationLog(result.getTable(), result.getId());
        return recordResponse(visitRecordMapper.toRecord(result, body.getOccurredAt(), creationLog), result.isCreated());
    }

    @PostMapping("/graduations")
    public ResponseEntity<ResponseDto> recordGraduation(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @RequestBody final GraduationRequestDto body) {
        var result = graduationService.recordGraduation(participantId, pillar, body);
        AuditLogResponseDto creationLog = auditLogService.getCreationLog(result.getTable(), result.getId());
        return recordResponse(graduationRecordMapper.toRecord(result, body.getOccurredAt(), creationLog), result.isCreated());
    }

    private static ResponseEntity<ResponseDto> recordResponse(final WeeFieldRecordResponseDto record, final boolean created) {
        return created ? ResponseUtils.created(record) : ResponseUtils.ok(record);
    }
}
