package com.stride.identity.merchant.service;

import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.shared.exception.NotFoundException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MerchantLookupTest {
    @Mock
    OrganisationRepository organisationRepository;

    @Test
    void requireWithCountryReturnsTheMerchantWhenFound() {
        Organisation merchant = new Organisation();
        merchant.setId(12L);
        when(organisationRepository.findByIdAndDeletedFalseWithCountry(12L)).thenReturn(Optional.of(merchant));

        assertThat(new MerchantLookup(organisationRepository).requireWithCountry(12L)).isSameAs(merchant);
    }

    @Test
    void requireWithCountryThrowsWhenMissingOrDeleted() {
        when(organisationRepository.findByIdAndDeletedFalseWithCountry(12L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new MerchantLookup(organisationRepository).requireWithCountry(12L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage(MerchantLookup.MERCHANT_NOT_FOUND);
    }
}
