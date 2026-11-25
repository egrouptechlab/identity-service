package com.egroup.creawmerl.platform.referrals.service;

import com.egroup.creawmerl.platform.referrals.dto.ReferralResponseDto;
import com.egroup.creawmerl.platform.referrals.dto.UpdateReferralDto;
import com.egroup.creawmerl.platform.referrals.model.Referral;
import com.egroup.creawmerl.platform.referrals.repository.ReferralRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Corrects the reason and notes of a pending referral, from the sending pillar ({@code PARTICIPANT_UPDATE} for the from-pillar). */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralUpdateService {

    private final ReferralRepository referralRepository;
    private final ReferralQueryService queryService;
    private final ReferralAccess access;

    /** Sets the fields sent; 422 once the referral is answered. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public ReferralResponseDto updateReferral(final int referralId, final UpdateReferralDto dto) {
        Referral referral = queryService.findReferral(referralId);
        access.requireToChange(referral, PermissionCode.PARTICIPANT_UPDATE, referral.getFromPillarId());
        if (!referral.isPending()) {
            throw ValidationException.field("status", UserMessages.REFERRAL_ANSWERED);
        }
        if (dto.triggerReason() != null) referral.setTriggerReason(trimToNull(dto.triggerReason()));
        if (dto.notes() != null) referral.setNotes(trimToNull(dto.notes()));
        referralRepository.saveAndFlush(referral);
        log.info("[REFERRAL][Update] pending referral updated: referralId={}", referralId);
        return queryService.toResponseDto(referral);
    }
}
