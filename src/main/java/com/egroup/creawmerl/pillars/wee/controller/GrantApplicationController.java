package com.egroup.creawmerl.pillars.wee.controller;

import com.egroup.creawmerl.pillars.wee.dto.CreateGrantApplicationDto;
import com.egroup.creawmerl.pillars.wee.dto.CreateGrantDisbursementDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationFiltersDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantDecisionDto;
import com.egroup.creawmerl.pillars.wee.dto.UpdateGrantAwardDto;
import com.egroup.creawmerl.pillars.wee.dto.UpdateGrantDisbursementDto;
import com.egroup.creawmerl.pillars.wee.service.GrantApplicationIntakeService;
import com.egroup.creawmerl.pillars.wee.service.GrantApplicationQueryService;
import com.egroup.creawmerl.pillars.wee.service.GrantAwardService;
import com.egroup.creawmerl.pillars.wee.service.GrantDisbursementService;
import com.egroup.creawmerl.pillars.wee.service.GrantSignoffService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * WEE grant applications on the portal (portal contract, Grants): the list and one application, the
 * sign-off steps, the award and its payments. Grant reports stay on {@code GrantReportController}.
 */
@RestController
@RequestMapping("/grants")
@RequiredArgsConstructor
public class GrantApplicationController {

    private final GrantApplicationQueryService queryService;
    private final GrantApplicationIntakeService intakeService;
    private final GrantSignoffService signoffService;
    private final GrantAwardService awardService;
    private final GrantDisbursementService disbursementService;

    @GetMapping
    public ResponseEntity<ResponseDto> listApplications(@Valid @ModelAttribute final GrantApplicationFiltersDto filters) {
        return ResponseUtils.ok(queryService.listApplications(filters));
    }

    @GetMapping(value = "/{id}", params = "!signoffs")
    public ResponseEntity<ResponseDto> getApplication(@PathVariable @Positive final int id, @RequestParam(required = false) final String include) {
        return ResponseUtils.ok(queryService.getApplication(id, include));
    }

    @GetMapping(value = "/{id}", params = "signoffs=true")
    public ResponseEntity<ResponseDto> getSignoffs(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getSignoffs(id));
    }

    @PostMapping(params = "!table")
    public ResponseEntity<ResponseDto> createApplication(@Valid @RequestBody final CreateGrantApplicationDto body) {
        return ResponseUtils.created(intakeService.createApplication(body));
    }

    @PostMapping("/{id}/prepare")
    public ResponseEntity<ResponseDto> prepare(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(signoffService.prepare(id));
    }

    @PostMapping("/{id}/review")
    public ResponseEntity<ResponseDto> review(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(signoffService.review(id));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ResponseDto> approve(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(signoffService.approve(id));
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<ResponseDto> decline(@PathVariable @Positive final int id, @Valid @RequestBody final GrantDecisionDto body) {
        return ResponseUtils.ok(signoffService.decline(id, body));
    }

    @PostMapping("/{id}/send-back")
    public ResponseEntity<ResponseDto> sendBack(@PathVariable @Positive final int id, @Valid @RequestBody final GrantDecisionDto body) {
        return ResponseUtils.ok(signoffService.sendBack(id, body));
    }

    @PatchMapping("/{id}/award")
    public ResponseEntity<ResponseDto> updateAward(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateGrantAwardDto body) {
        return ResponseUtils.ok(awardService.updateAward(id, body));
    }

    @PostMapping("/{id}/disbursements")
    public ResponseEntity<ResponseDto> createDisbursement(@PathVariable @Positive final int id, @Valid @RequestBody final CreateGrantDisbursementDto body) {
        return ResponseUtils.created(disbursementService.createDisbursement(id, body));
    }

    @PatchMapping("/{id}/disbursements/{disbursementId}")
    public ResponseEntity<ResponseDto> updateDisbursement(@PathVariable @Positive final int id, @PathVariable @Positive final int disbursementId,
                                                          @Valid @RequestBody final UpdateGrantDisbursementDto body) {
        return ResponseUtils.ok(disbursementService.updateDisbursement(id, disbursementId, body));
    }
}
