package com.stride.identity.reference;

import lombok.Builder;
import lombok.Value;

/** Identity's country as Collection and Payout receive it, sent after its currency. */
@Value
@Builder
public class ReferenceCountryCopy {
    Short id;
    String countryCode;
    String alpha3Code;
    String numericCode;
    String name;
    String currencyCode;
    String dialCode;
    Byte nationalNumberLength;
}
