package com.egroup.creawmerl.reporting.controller;

import com.egroup.creawmerl.reporting.service.summary.FieldPillarMetricsService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** A pillar's numbers for the field app's Home screen. */
@RestController
@RequiredArgsConstructor
public class FieldPillarSummaryController {

    private final FieldPillarMetricsService fieldMetricsService;

    @GetMapping("/field/pillars/{pillar}/summary")
    public ResponseEntity<ResponseDto> summarise(@PathVariable final String pillar) {
        return ResponseUtils.ok(fieldMetricsService.summarisePillar(pillar));
    }
}
