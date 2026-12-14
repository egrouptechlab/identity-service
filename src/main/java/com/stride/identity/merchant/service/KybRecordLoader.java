package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.KycCheck;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.platform.organisation.OrganisationPerson;
import com.stride.identity.merchant.repository.KycCheckRepository;
import com.stride.identity.merchant.repository.KycDocumentRepository;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Loads a merchant's {@link KybRecords} in three queries. */
@Component
@RequiredArgsConstructor
public class KybRecordLoader {

    /** An id no row has. */
    private static final long NO_SUCH_ID = -1L;

    private final OrganisationPersonRepository organisationPersonRepository;
    private final KycDocumentRepository kycDocumentRepository;
    private final KycCheckRepository kycCheckRepository;

    public KybRecords load(final long merchantId) {
        List<OrganisationPerson> personLinks = organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(merchantId);
        List<Long> personIds = orNoMatch(personLinks.stream().map(link -> link.getPerson().getId()).toList());
        List<KycDocument> documents = kycDocumentRepository.findForMerchant(merchantId, personIds);
        List<Long> documentIds = orNoMatch(documents.stream().map(KycDocument::getId).toList());
        List<KycCheck> checks = kycCheckRepository.findForMerchant(merchantId, personIds, documentIds);
        return new KybRecords(personLinks, documents, checks);
    }

    /** {@code ids} itself, or a list matching no row when it is empty: SQL Server rejects an empty {@code IN ()}. */
    private static List<Long> orNoMatch(final List<Long> ids) {
        return ids.isEmpty() ? List.of(NO_SUCH_ID) : ids;
    }
}
