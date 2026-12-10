package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.KycCheck;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.platform.organisation.OrganisationPerson;
import com.stride.identity.merchant.repository.KycCheckRepository;
import com.stride.identity.merchant.repository.KycDocumentRepository;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.shared.util.IdLists;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Loads a merchant's {@link KybRecords} in three queries. */
@Component
@RequiredArgsConstructor
public class KybRecordLoader {

    private final OrganisationPersonRepository organisationPersonRepository;
    private final KycDocumentRepository kycDocumentRepository;
    private final KycCheckRepository kycCheckRepository;

    public KybRecords load(final long merchantId) {
        List<OrganisationPerson> personLinks = organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(merchantId);
        List<Long> personIds = IdLists.orNoMatch(personLinks.stream().map(link -> link.getPerson().getId()).toList());
        List<KycDocument> documents = kycDocumentRepository.findForMerchant(merchantId, personIds);
        List<Long> documentIds = IdLists.orNoMatch(documents.stream().map(KycDocument::getId).toList());
        List<KycCheck> checks = kycCheckRepository.findForMerchant(merchantId, personIds, documentIds);
        return new KybRecords(personLinks, documents, checks);
    }
}
