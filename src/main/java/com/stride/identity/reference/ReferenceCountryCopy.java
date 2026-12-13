package com.stride.identity.reference;

/** Existing Identity country row sent after its currency. */
public record ReferenceCountryCopy(Short id, String countryCode, String alpha3Code,
                                   String numericCode, String name, String currencyCode,
                                   String dialCode, Byte nationalNumberLength) {
}
