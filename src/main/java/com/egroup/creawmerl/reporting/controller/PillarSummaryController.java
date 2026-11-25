package com.egroup.creawmerl.reporting.controller;

import com.egroup.creawmerl.reporting.service.summary.PillarSummaryQueryService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** A pillar's summary for the portal's pillar page. */
@RestController
@RequiredArgsConstructor
public class PillarSummaryController {

    private final PillarSummaryQueryService summaryQueryService;

    @GetMapping("/pillars/{pillar}/summary")
    public ResponseEntity<ResponseDto> summarise(@PathVariable final String pillar, @RequestParam(required = false) final String period) {
        return ResponseUtils.ok(summaryQueryService.summarisePillar(pillar, period));
    }
}
