package com.egroup.creawmerl.platform.enrolment.controller;

import com.egroup.creawmerl.platform.enrolment.dto.CaseloadFiltersDto;
import com.egroup.creawmerl.platform.enrolment.dto.CreateEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.CreateStageEventDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentResultDto;
import com.egroup.creawmerl.platform.enrolment.service.EnrollmentFieldQueryService;
import com.egroup.creawmerl.platform.enrolment.service.EnrollmentIntakeService;
import com.egroup.creawmerl.platform.enrolment.service.StageEventService;
import com.egroup.creawmerl.shared.dto.FiltersDto;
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
 * The field app's enrolment routes: enrol a participant, read an enrolment and a pillar's caseload, and
 * record and list stage events. {@code :pillar} is a pillar code ({@code VAWG}) or id.
 *
 * <p>Served under {@code /field} (mobile contract, Enrolments and stage events).
 */
@RestController
@RequestMapping("/field")
@RequiredArgsConstructor
public class EnrollmentFieldController {

    private final EnrollmentIntakeService intakeService;
    private final EnrollmentFieldQueryService queryService;
    private final StageEventService stageEventService;

    /** 201 for a new enrolment, 200 with the same enrolment when the {@code clientId} was already enrolled. */
    @PostMapping("/participants/{id}/enrolments")
    public ResponseEntity<ResponseDto> enrol(@PathVariable @Positive final int id, @Valid @RequestBody final CreateEnrollmentDto body) {
        return toResponse(intakeService.enrolFromField(id, body));
    }

    @GetMapping("/participants/{id}/enrolments/{pillar}")
    public ResponseEntity<ResponseDto> getEnrollment(@PathVariable @Positive final int id, @PathVariable final String pillar) {
        return ResponseUtils.ok(queryService.getEnrollment(id, pillar));
    }

    @GetMapping("/pillars/{pillar}/enrolments")
    public ResponseEntity<ResponseDto> listCaseload(@PathVariable final String pillar, @Valid @ModelAttribute final CaseloadFiltersDto filters) {
        return ResponseUtils.ok(queryService.listCaseload(pillar, filters));
    }

    @GetMapping("/participants/{id}/enrolments/{pillar}/stage-events")
    public ResponseEntity<ResponseDto> listStageEvents(@PathVariable @Positive final int id, @PathVariable final String pillar,
                                                       @Valid @ModelAttribute final FiltersDto filters) {
        return ResponseUtils.ok(queryService.listStageEvents(id, pillar, filters));
    }

    /** 201 with the updated enrolment, 200 when the {@code clientId} was already recorded. */
    @PostMapping("/participants/{id}/enrolments/{pillar}/stage-events")
    public ResponseEntity<ResponseDto> recordStageEvent(@PathVariable @Positive final int id, @PathVariable final String pillar,
                                                        @Valid @RequestBody final CreateStageEventDto body) {
        return toResponse(stageEventService.recordStageEvent(id, pillar, body));
    }

    private static ResponseEntity<ResponseDto> toResponse(final EnrollmentResultDto result) {
        return result.created() ? ResponseUtils.created(result.enrollment()) : ResponseUtils.ok(result.enrollment());
    }
}
