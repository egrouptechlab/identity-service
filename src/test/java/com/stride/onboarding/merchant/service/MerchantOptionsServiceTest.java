package com.stride.onboarding.merchant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MerchantOptionsServiceTest {

    @Test
    void exposesPortalContractKeysAndValues() throws Exception {
        var options = new MerchantOptionsService().options();
        var json = new ObjectMapper().valueToTree(options);

        assertThat(json.has("organisation_types")).isTrue();
        assertThat(json.has("address_types")).isTrue();
        assertThat(json.has("document_types")).isTrue();
        assertThat(json.get("countries").get(0).get("code").asText()).isEqualTo("KE");
        assertThat(json.get("document_types").get("organisation").size()).isEqualTo(6);
        assertThat(json.get("document_types").get("person").size()).isEqualTo(3);
    }
}
