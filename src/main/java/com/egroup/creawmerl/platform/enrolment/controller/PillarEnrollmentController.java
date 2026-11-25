package com.egroup.creawmerl.platform.enrolment.controller;

import com.egroup.creawmerl.platform.enrolment.dto.CreatePillarEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentFiltersDto;
import com.egroup.creawmerl.platform.enrolment.dto.UpdatePillarEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.EnrollmentIntakeService;
import com.egroup.creawmerl.platform.enrolment.service.PillarEnrollmentQueryService;
import com.egroup.creawmerl.platform.enrolment.service.PillarEnrollmentUpdateService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A pillar's enrolment register on the portal: list, read, enrol a participant or a WRO, and correct the
 * entry category. {@code :pillar} is a pillar code or id.
 *
 * <p>Served at {@code /pillars/:pillar/enrolments} (portal contract, Pillar programme records).
 */
@RestController
@RequestMapping("/pillars/{pillar}/enrolments")
@RequiredArgsConstructor
public class PillarEnrollmentController {

    private final PillarEnrollmentQueryService queryService;
    private final EnrollmentIntakeService intakeService;
    private final PillarEnrollmentUpdateService updateService;

    @GetMapping
    public ResponseEntity<ResponseDto> listEnrollments(@PathVariable final String pillar, @Valid @ModelAttribute final PillarEnrollmentFiltersDto filters) {
        return ResponseUtils.ok(queryService.listEnrollments(pillar, filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getEnrollment(@PathVariable final String pillar, @PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getEnrollment(pillar, id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> enrol(@PathVariable final String pillar, @Valid @RequestBody final CreatePillarEnrollmentDto body) {
        return ResponseUtils.created(intakeService.enrolInPillar(pillar, body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateEnrollment(@PathVariable final String pillar, @PathVariable @Positive final int id,
                                                        @Valid @RequestBody final UpdatePillarEnrollmentDto body) {
        return ResponseUtils.ok(updateService.updateEnrollment(pillar, id, body));
    }
}
