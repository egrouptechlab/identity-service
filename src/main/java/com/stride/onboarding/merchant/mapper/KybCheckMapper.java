package com.stride.onboarding.merchant.mapper;

import com.stride.onboarding.merchant.dto.KybCheckRequest;
import com.stride.onboarding.merchant.dto.MerchantProfileDto;
import com.stride.onboarding.merchant.model.KycCheck;
import com.stride.onboarding.merchant.model.MerchantCodes;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** Converts KYB checks: a recorded result into a new {@code kyc_check} row, and a row into the profile DTO. */
@Component
public class KybCheckMapper {

    /**
     * @param provider {@code MANUAL}, or the name of the provider that ran the check
     * @param note     the staff member's note for a manual check, otherwise {@code null}
     */
    public KycCheck toNewCheck(final long merchantId, final KybCheckRequest request, final String provider, final String result,
                               final String note, final Instant now) {
        KycCheck check = new KycCheck();
        switch (request.subjectType()) {
            case MerchantCodes.ORGANISATION -> check.setOrganisationId(merchantId);
            case MerchantCodes.PERSON -> check.setPersonId(request.subjectId());
            default -> check.setKycDocumentId(request.subjectId());
        }
        check.setProvider(provider);
        check.setResult(result);
        check.setNote(note);
        check.setCreatedAt(now);
        return check;
    }

    /**
     * @param subjectName the merchant's trading name, the person's name or the document's type
     * @param checkedBy   name of the staff member who recorded a manual check, otherwise {@code null}
     */
    public MerchantProfileDto.Check toCheckDto(final KycCheck check, final String subjectName, final String checkedBy) {
        return new MerchantProfileDto.Check(check.getId(), check.subjectType(), check.subjectId(), subjectName,
                check.getProvider(), check.getResult(), check.getNote(), checkedBy, check.getCreatedAt());
    }
}
