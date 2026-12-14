package com.stride.identity.merchant.model;

import com.stride.identity.merchant.dto.MerchantFeatureResponse;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/** How far one merchant has got through onboarding, as its list row shows it. */
@Value
@Builder
public class MerchantProgress {
    String kybStatus;
    String kybStatusDescription;
    Stage stage;
    EffectiveStatus effectiveStatus;
    List<MerchantFeatureResponse> features;
}
