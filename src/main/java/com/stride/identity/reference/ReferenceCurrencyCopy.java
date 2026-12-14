package com.stride.identity.reference;

import lombok.Builder;
import lombok.Value;

/** Identity's currency as Collection, Payout and Finance receive it. */
@Value
@Builder
public class ReferenceCurrencyCopy {
    Short id;
    String currencyCode;
    String numericCode;
    String name;
    Integer minorUnits;
}
