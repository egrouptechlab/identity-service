package com.stride.identity.platform.reference;

/**
 * Review status of a {@link com.stride.identity.merchant.model.KycDocument}: {@code UPLOADED} until a
 * reviewer {@code ACCEPTED} or {@code REJECTED} it. Stored by name.
 */
public enum DocumentStatus {
    UPLOADED,
    ACCEPTED,
    REJECTED
}
