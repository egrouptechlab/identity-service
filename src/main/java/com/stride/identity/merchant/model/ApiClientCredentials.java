package com.stride.identity.merchant.model;

import lombok.Value;

/** A new API client's generated public client key and the bcrypt hash of its secret; the secret itself is never stored. */
@Value
public class ApiClientCredentials {
    String clientKey;
    String secretHash;
}
