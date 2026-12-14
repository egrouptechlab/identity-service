package com.stride.identity.merchant.mapper;

import com.stride.identity.merchant.dto.KybCheckRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.model.KycCheck;
import com.stride.identity.merchant.model.MerchantCodes;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** Converts KYB checks: a recorded result into a new {@code kyc_check} row, and a row into the profile DTO. */
@Component
public class KybCheckMapper {

    /**
     * @param provider {@code MANUAL}, or the name of the provider that ran the check
     * @param note     the back-office user's note for a manual check, otherwise {@code null}
     */
    public KycCheck toNewCheck(final long merchantId, final KybCheckRequest request, final String provider, final String result,
                               final String note, final Instant now) {
        KycCheck check = new KycCheck();
        switch (request.getSubjectType()) {
            case ORGANISATION -> check.setOrganisationId(merchantId);
            case PERSON -> check.setPersonId(request.getSubjectId());
            case DOCUMENT -> check.setKycDocumentId(request.getSubjectId());
        }
        check.setProvider(provider);
        check.setResult(result);
        check.setNote(note);
        check.setCreatedAt(now);
        return check;
    }

    /**
     * @param subjectName the merchant's trading name, the person's name or the document's type
     * @param checkedBy   name of the back-office user who recorded a manual check, otherwise {@code null}
     */
    public MerchantProfileResponse.Check toCheckResponse(final KycCheck check, final String subjectName, final String checkedBy) {
        return MerchantProfileResponse.Check.builder()
                .id(check.getId())
                .subjectType(check.subjectType())
                .subjectId(check.subjectId())
                .subjectName(subjectName)
                .provider(check.getProvider())
                .result(check.getResult())
                .note(check.getNote())
                .checkedBy(checkedBy)
                .createdAt(check.getCreatedAt())
                .build();
    }
}
