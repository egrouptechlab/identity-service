package com.egroup.creawmerl.platform.referrals.controller;

import com.egroup.creawmerl.platform.referrals.dto.CreateReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralFiltersDto;
import com.egroup.creawmerl.platform.referrals.dto.RespondToReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.UpdateReferralDto;
import com.egroup.creawmerl.platform.referrals.service.ReferralCreateService;
import com.egroup.creawmerl.platform.referrals.service.ReferralQueryService;
import com.egroup.creawmerl.platform.referrals.service.ReferralResponseService;
import com.egroup.creawmerl.platform.referrals.service.ReferralUpdateService;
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
 * The portal's referrals: list, read, refer, correct the reason, answer (accept, decline, withdraw), and the
 * create form's catalogs of origins and destinations.
 *
 * <p>Served at {@code /referrals} (portal contract, Referrals).
 */
@RestController
@RequestMapping("/referrals")
@RequiredArgsConstructor
public class ReferralController {

    private final ReferralQueryService queryService;
    private final ReferralCreateService createService;
    private final ReferralUpdateService updateService;
    private final ReferralResponseService responseService;

    @GetMapping
    public ResponseEntity<ResponseDto> listReferrals(@Valid @ModelAttribute final ReferralFiltersDto filters) {
        return ResponseUtils.ok(queryService.listReferrals(filters));
    }

    @GetMapping("/origins")
    public ResponseEntity<ResponseDto> listOrigins(@RequestParam(required = false) final String search) {
        return ResponseUtils.ok(queryService.listOrigins(search));
    }

    @GetMapping("/destinations")
    public ResponseEntity<ResponseDto> getDestinations() {
        return ResponseUtils.ok(queryService.getDestinations());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getReferral(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getReferral(id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createReferral(@Valid @RequestBody final CreateReferralDto body) {
        return ResponseUtils.created(createService.createReferral(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateReferral(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateReferralDto body) {
        return ResponseUtils.ok(updateService.updateReferral(id, body));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<ResponseDto> acceptReferral(@PathVariable @Positive final int id, @Valid @RequestBody(required = false) final RespondToReferralDto body) {
        return ResponseUtils.ok(responseService.acceptReferral(id, body));
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<ResponseDto> declineReferral(@PathVariable @Positive final int id, @Valid @RequestBody(required = false) final RespondToReferralDto body) {
        return ResponseUtils.ok(responseService.declineReferral(id, body));
    }

    @PostMapping("/{id}/withdraw")
    public ResponseEntity<ResponseDto> withdrawReferral(@PathVariable @Positive final int id, @Valid @RequestBody(required = false) final RespondToReferralDto body) {
        return ResponseUtils.ok(responseService.withdrawReferral(id, body));
    }
}
