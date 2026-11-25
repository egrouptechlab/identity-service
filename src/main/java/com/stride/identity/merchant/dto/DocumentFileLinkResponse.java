package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** Where a KYB document's file is, as the portal sent it at upload. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record DocumentFileLinkResponse(String url) {
}
