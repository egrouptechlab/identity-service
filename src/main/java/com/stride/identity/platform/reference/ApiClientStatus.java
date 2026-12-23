package com.stride.identity.platform.reference;

/**
 * Status of an {@link com.stride.identity.platform.account.ApiClient}. Only an {@code ACTIVE} client
 * can obtain tokens; {@code REVOKED} is final. Stored by name.
 */
public enum ApiClientStatus {
    ACTIVE,
    SUSPENDED,
    REVOKED
}
