package com.stride.identity.reference;

/** Shared currency REST payload sent to Collection, Payout, and Finance. */
public record ReferenceCurrencyCopy(Short id, String currencyCode, String numericCode,
                                    String name, Integer minorUnits) {
}
