package com.stride.identity.merchant.dto;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;
import java.util.Map;

/** Reference values consumed by the portal's merchant capture forms. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MerchantOptionsResponse(
        List<Option> countries,
        List<Option> organisationTypes,
        List<Option> addressTypes,
        List<Option> relationships,
        List<Option> idTypes,
        Map<String, List<Option>> documentTypes) {

    public record Option(String code, String name) {
    }
}
