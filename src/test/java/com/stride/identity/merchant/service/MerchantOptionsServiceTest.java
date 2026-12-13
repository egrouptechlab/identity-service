package com.stride.identity.merchant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.CountryRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import static org.assertj.core.api.Assertions.assertThat;

class MerchantOptionsServiceTest {

    @Test
    void exposesPortalContractKeysAndValues() throws Exception {
        CountryRepository countries = mock(CountryRepository.class);
        Country kenya = mock(Country.class);
        Country zambia = mock(Country.class);
        when(kenya.getCountryCode()).thenReturn("KE");
        when(kenya.getName()).thenReturn("Kenya");
        when(zambia.getCountryCode()).thenReturn("ZM");
        when(zambia.getName()).thenReturn("Zambia");
        when(countries.findByDeletedFalseOrderByCountryCodeAsc()).thenReturn(List.of(kenya, zambia));
        var options = new MerchantOptionsService(countries).options();
        var json = new ObjectMapper().valueToTree(options);

        assertThat(json.has("organisationTypes")).isTrue();
        assertThat(json.has("addressTypes")).isTrue();
        assertThat(json.has("documentTypes")).isTrue();
        assertThat(json.get("countries").get(0).get("code").asText()).isEqualTo("KE");
        assertThat(json.get("countries").get(1).get("code").asText()).isEqualTo("ZM");
        assertThat(json.get("documentTypes").get("organisation").size()).isEqualTo(6);
        assertThat(json.get("documentTypes").get("person").size()).isEqualTo(3);
    }
}
