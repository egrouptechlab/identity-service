package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Checks that a document or person link belongs to the requested merchant. */
@Component
@RequiredArgsConstructor
public class MerchantDocumentOwnership {
    private final OrganisationPersonRepository organisationPersonRepository;

    public boolean isLinkedPerson(long merchantId, long personId) {
        return organisationPersonRepository.existsByOrganisationIdAndPerson_IdAndDeletedFalse(merchantId, personId);
    }

    public boolean belongsToMerchant(KycDocument document, long merchantId) {
        if (document.getOrganisationId() != null) {
            return document.getOrganisationId() == merchantId;
        }
        return document.getPersonId() != null && isLinkedPerson(merchantId, document.getPersonId());
    }
}
