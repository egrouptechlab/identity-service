package com.stride.identity.merchant.model;

import lombok.Value;

/** A new API client's validated name, environment and access-token lifetime. */
@Value
public class ApiClientSettings {
    String name;
    String environment;
    int accessTokenTtlSeconds;
}
