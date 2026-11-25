package com.stride.identity.merchant.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MerchantFeature: API feature names and the product codes they are stored under")
class MerchantFeatureTest {

    @Test
    @DisplayName("a feature's product code maps back to the feature")
    void mapsProductCodesToFeatures() {
        assertThat(MerchantFeature.fromProductCode("PSP_COLLECTION")).contains(MerchantFeature.COLLECTION);
        assertThat(MerchantFeature.fromProductCode("PSP_PAYOUT")).contains(MerchantFeature.PAYOUT);
        assertThat(MerchantFeature.COLLECTION.productCode()).isEqualTo("PSP_COLLECTION");
    }

    @Test
    @DisplayName("the KYB product and every other product are not merchant features")
    void otherProductsAreNotFeatures() {
        assertThat(MerchantFeature.fromProductCode("psp")).isEmpty();
        assertThat(MerchantFeature.fromProductCode("lms")).isEmpty();
        assertThat(MerchantFeature.fromProductCode(null)).isEmpty();
    }
}
