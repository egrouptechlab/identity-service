package com.stride.identity.merchant.dto;


/** A created or rotated client with its new secret. The secret is shown in this response only. */
public record ApiClientSecretResponse(ApiClientResponse client, String clientSecret) {
}
