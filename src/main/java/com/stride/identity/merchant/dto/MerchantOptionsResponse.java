package com.stride.identity.merchant.dto;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/** Reference values consumed by the portal's merchant capture forms. */
@Value
@Builder
public class MerchantOptionsResponse {
    List<Option> countries;
    List<Option> organisationTypes;
    List<Option> addressTypes;
    List<Option> relationships;
    List<Option> idTypes;
    Map<String, List<Option>> documentTypes;

    @Value
    public static class Option {
        String code;
        String name;
    }
}
