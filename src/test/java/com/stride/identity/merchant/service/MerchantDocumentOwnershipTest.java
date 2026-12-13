package com.stride.identity.merchant.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.mock;

import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import org.junit.jupiter.api.Test;

class MerchantDocumentOwnershipTest {
    @Test
    void organisationOwnerTakesPrecedenceOverAConflictingPersonLink() {
        OrganisationPersonRepository people = mock(OrganisationPersonRepository.class);
        KycDocument document = new KycDocument();
        document.setOrganisationId(9L);
        document.setPersonId(42L);

        assertThat(new MerchantDocumentOwnership(people).belongsToMerchant(document, 12L)).isFalse();
        verifyNoInteractions(people);
    }
}
