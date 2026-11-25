package com.egroup.creawmerl.pillars.wee.controller;

import com.egroup.creawmerl.pillars.wee.dto.CreateTrainingEnrollmentDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentFiltersDto;
import com.egroup.creawmerl.pillars.wee.dto.UpdateTrainingEnrollmentDto;
import com.egroup.creawmerl.pillars.wee.service.TrainingEnrollmentQueryService;
import com.egroup.creawmerl.pillars.wee.service.TrainingEnrollmentService;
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

/** Portal resource for WEE skills-training placements. */
@RestController
@RequestMapping("/pillars/wee/training-enrollments")
@RequiredArgsConstructor
public class TrainingEnrollmentController {

    private final TrainingEnrollmentQueryService queryService;
    private final TrainingEnrollmentService enrollmentService;

    @GetMapping
    public ResponseEntity<ResponseDto> listPlacements(@Valid @ModelAttribute final TrainingEnrollmentFiltersDto filters) {
        return ResponseUtils.ok(queryService.listPlacements(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getPlacement(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getPlacement(id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createPlacement(@Valid @RequestBody final CreateTrainingEnrollmentDto body) {
        return ResponseUtils.created(enrollmentService.createPlacement(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updatePlacement(@PathVariable @Positive final int id,
                                                       @Valid @RequestBody final UpdateTrainingEnrollmentDto body) {
        return ResponseUtils.ok(enrollmentService.updatePlacement(id, body));
    }
}
