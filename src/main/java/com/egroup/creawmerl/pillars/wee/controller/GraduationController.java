package com.egroup.creawmerl.pillars.wee.controller;

import com.egroup.creawmerl.pillars.wee.dto.GraduationFiltersDto;
import com.egroup.creawmerl.pillars.wee.dto.GraduationRejectionDto;
import com.egroup.creawmerl.pillars.wee.service.GraduationApprovalService;
import com.egroup.creawmerl.pillars.wee.service.GraduationQueryService;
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
 * WEE graduations on the portal: the list a pillar lead works from, one graduation, and the decision
 * on a recommendation ({@code GRADUATION_APPROVE} for WEE at the route).
 */
@RestController
@RequestMapping("/pillars/wee/graduations")
@RequiredArgsConstructor
public class GraduationController {

    private final GraduationQueryService queryService;
    private final GraduationApprovalService approvalService;

    @GetMapping
    public ResponseEntity<ResponseDto> listGraduations(@Valid @ModelAttribute final GraduationFiltersDto filters) {
        return ResponseUtils.ok(queryService.listGraduations(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getGraduation(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getGraduation(id));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ResponseDto> approve(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(approvalService.approve(id));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ResponseDto> reject(@PathVariable @Positive final int id, @Valid @RequestBody final GraduationRejectionDto body) {
        return ResponseUtils.ok(approvalService.reject(id, body));
    }
}
