package com.egroup.creawmerl.pillars.vawg.controller;

import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionRequestDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseRequestDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionRequestDto;
import com.egroup.creawmerl.pillars.vawg.dto.RiskAssessmentRequestDto;
import com.egroup.creawmerl.pillars.vawg.mapper.VawgFieldRecordMapper;
import com.egroup.creawmerl.pillars.vawg.service.CounsellingSessionQueryService;
import com.egroup.creawmerl.pillars.vawg.service.CounsellingSessionService;
import com.egroup.creawmerl.pillars.vawg.service.LegalCaseIntakeService;
import com.egroup.creawmerl.pillars.vawg.service.LegalQueryService;
import com.egroup.creawmerl.pillars.vawg.service.MediationQueryService;
import com.egroup.creawmerl.pillars.vawg.service.MediationSessionService;
import com.egroup.creawmerl.pillars.vawg.service.RiskAssessmentQueryService;
import com.egroup.creawmerl.pillars.vawg.service.RiskAssessmentService;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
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
 * Typed VAWG field captures and their history, through the same services as the portal's routes and answered
 * with the same rows. New records return 201 and offline replays of a {@code clientId} return 200; each history
 * list is a page of the participant's records of that form, in id order. The enrolment always comes from the
 * path, never the body or query, so a capture or a list can't reach another survivor's records.
 */
@RestController
@RequestMapping("/field/participants/{participantId}/enrolments/{pillar}/records")
@RequiredArgsConstructor
public class VawgFieldRecordController {

    private final VawgAccess access;
    private final VawgFieldRecordMapper fieldRecordMapper;
    private final RiskAssessmentService riskAssessmentService;
    private final CounsellingSessionService counsellingSessionService;
    private final LegalCaseIntakeService legalCaseIntakeService;
    private final MediationSessionService mediationSessionService;
    private final RiskAssessmentQueryService riskAssessmentQueryService;
    private final CounsellingSessionQueryService counsellingSessionQueryService;
    private final LegalQueryService legalQueryService;
    private final MediationQueryService mediationQueryService;

    @GetMapping("/risk-assessments")
    public ResponseEntity<ResponseDto> listRiskAssessments(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @ModelAttribute final PagedFiltersDto paging) {
        int enrollmentId = access.requireParticipantEnrollment(participantId, pillar).id();
        return ResponseUtils.ok(riskAssessmentQueryService.listEnrollmentAssessments(enrollmentId, paging));
    }

    @GetMapping("/counselling-sessions")
    public ResponseEntity<ResponseDto> listCounsellingSessions(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @ModelAttribute final PagedFiltersDto paging) {
        int enrollmentId = access.requireParticipantEnrollment(participantId, pillar).id();
        return ResponseUtils.ok(counsellingSessionQueryService.listSessions(fieldRecordMapper.toRecordFilters(enrollmentId, paging)));
    }

    @GetMapping("/legal-cases")
    public ResponseEntity<ResponseDto> listLegalCases(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @ModelAttribute final PagedFiltersDto paging) {
        int enrollmentId = access.requireParticipantEnrollment(participantId, pillar).id();
        return ResponseUtils.ok(legalQueryService.listCases(fieldRecordMapper.toRecordFilters(enrollmentId, paging)));
    }

    @GetMapping("/mediation-sessions")
    public ResponseEntity<ResponseDto> listMediationSessions(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @ModelAttribute final PagedFiltersDto paging) {
        int enrollmentId = access.requireParticipantEnrollment(participantId, pillar).id();
        return ResponseUtils.ok(mediationQueryService.listSessions(fieldRecordMapper.toMediationSessionFilters(enrollmentId, paging)));
    }

    @PostMapping("/risk-assessments")
    public ResponseEntity<ResponseDto> recordRiskAssessment(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @RequestBody final RiskAssessmentRequestDto body) {
        int enrollmentId = access.requireParticipantEnrollment(participantId, pillar).id();
        var result = riskAssessmentService.recordAssessment(fieldRecordMapper.toCreateRiskAssessment(enrollmentId, body), body.getOccurredAt());
        return recordResponse(result.assessment(), result.created());
    }

    @PostMapping("/counselling-sessions")
    public ResponseEntity<ResponseDto> recordCounsellingSession(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @RequestBody final CounsellingSessionRequestDto body) {
        int enrollmentId = access.requireParticipantEnrollment(participantId, pillar).id();
        var result = counsellingSessionService.logFieldSession(fieldRecordMapper.toCreateCounsellingSession(enrollmentId, body), body.getOccurredAt());
        return recordResponse(result.session(), result.created());
    }

    @PostMapping("/legal-cases")
    public ResponseEntity<ResponseDto> recordLegalCase(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @RequestBody final LegalCaseRequestDto body) {
        int enrollmentId = access.requireParticipantEnrollment(participantId, pillar).id();
        var result = legalCaseIntakeService.openFieldCase(fieldRecordMapper.toCreateLegalCase(enrollmentId, body),
                body.getDocuments(), body.getOccurredAt());
        return recordResponse(result.legalCase(), result.created());
    }

    @PostMapping("/mediation-sessions")
    public ResponseEntity<ResponseDto> recordMediationSession(
            @PathVariable @Positive final int participantId, @PathVariable final String pillar,
            @Valid @RequestBody final MediationSessionRequestDto body) {
        int enrollmentId = access.requireParticipantEnrollment(participantId, pillar).id();
        // caseType is used only when this sitting opens the enrolment's mediation.
        var result = mediationSessionService.logFieldSession(enrollmentId, body.getAnswers().getCaseType(),
                fieldRecordMapper.toCreateMediationSession(body), body.getDocuments(), body.getOccurredAt());
        return recordResponse(result.session(), result.created());
    }

    private static ResponseEntity<ResponseDto> recordResponse(final Object record, final boolean created) {
        return created ? ResponseUtils.created(record) : ResponseUtils.ok(record);
    }
}
