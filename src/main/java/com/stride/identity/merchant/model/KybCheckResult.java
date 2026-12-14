package com.stride.identity.merchant.model;

import lombok.Value;

/** The outcome of one KYB check before it is saved: who ran it, its result, and a back-office note for a manual check. */
@Value
public class KybCheckResult {
    /** {@code MANUAL}, or the name of the provider that ran the check. */
    String provider;
    String result;
    /** The back-office user's note for a manual check, otherwise {@code null}. */
    String note;
}
