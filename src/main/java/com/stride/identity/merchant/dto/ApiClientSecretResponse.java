package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** A created or rotated client with its new secret. The secret is shown in this response only. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ApiClientSecretResponse(ApiClientResponse client, String clientSecret) {
}
