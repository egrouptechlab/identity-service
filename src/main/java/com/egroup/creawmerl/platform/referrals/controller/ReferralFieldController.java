package com.egroup.creawmerl.platform.referrals.controller;

import com.egroup.creawmerl.platform.referrals.dto.CreateFieldReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.FieldReferralResultDto;
import com.egroup.creawmerl.platform.referrals.service.ReferralCreateService;
import com.egroup.creawmerl.platform.referrals.service.ReferralQueryService;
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
 * The field app's referrals: refer a participant to another pillar, and list a participant's referrals.
 *
 * <p>Served under {@code /field} (mobile contract, Referrals).
 */
@RestController
@RequestMapping("/field")
@RequiredArgsConstructor
public class ReferralFieldController {

    private final ReferralCreateService createService;
    private final ReferralQueryService queryService;

    /** 201 for a new referral, 200 with the same referral when the {@code clientId} was already used. */
    @PostMapping("/referrals")
    public ResponseEntity<ResponseDto> createReferral(@Valid @RequestBody final CreateFieldReferralDto body) {
        FieldReferralResultDto result = createService.createFromField(body);
        return result.created() ? ResponseUtils.created(result.referral()) : ResponseUtils.ok(result.referral());
    }

    @GetMapping("/participants/{id}/referrals")
    public ResponseEntity<ResponseDto> listParticipantReferrals(@PathVariable @Positive final int id, @Valid @ModelAttribute final FiltersDto filters) {
        return ResponseUtils.ok(queryService.listParticipantReferrals(id, filters));
    }
}
