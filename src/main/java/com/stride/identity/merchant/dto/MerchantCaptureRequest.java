package com.stride.identity.merchant.dto;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/**
 * Input for capturing a merchant's legal profile, contact addresses, and linked KYB people in one
 * request. The service creates the merchant and its initial pending KYB record transactionally.
 */
@Value
@Builder
@Jacksonized
public class MerchantCaptureRequest {
    @NotBlank
    @Size(max = 150)
    String legalName;
    @NotBlank
    @Size(max = 150)
    String tradingName;
    @NotBlank
    @Size(max = 30)
    String organisationType;
    @NotBlank
    @Size(max = 40)
    String registrationNumber;
    @Size(max = 20)
    String taxNumber;
    @Email
    @Size(max = 254)
    String email;
    @Pattern(regexp = "[1-9][0-9]{1,14}")
    String phoneNumber;
    @Pattern(regexp = "https://.+")
    @Size(max = 255)
    String website;
    @NotBlank
    @Pattern(regexp = "[A-Z]{2}")
    String countryCode;
    @NotNull
    @Size(max = 3)
    List<@Valid Address> addresses;
    @NotNull
    @Size(min = 1, max = 20)
    List<@Valid Person> people;

    @Value

    @Builder

    @Jacksonized

    public static class Address {

        @NotBlank
        @Size(max = 20)
        String addressType;

        @NotBlank
        @Size(max = 150)
        String addressLine1;

        @Size(max = 150)
        String addressLine2;

        @NotBlank
        @Size(max = 80)
        String city;

        @Size(max = 80)
        String region;

        @Size(max = 20)
        String postalCode;

        @NotBlank
        @Pattern(regexp = "[A-Z]{2}")
        String countryCode;

    }

    @Value

    @Builder

    @Jacksonized

    public static class Person {

        @NotBlank
        @Size(max = 30)
        String relationship;

        @Size(max = 80)
        String positionTitle;

        @NotBlank
        @Size(max = 80)
        String firstName;

        @Size(max = 80)
        String middleName;

        @NotBlank
        @Size(max = 80)
        String lastName;

        @Size(max = 30)
        String idType;

        @Size(max = 30)
        String idNumber;

        @Pattern(regexp = "[1-9][0-9]{1,14}")
        String phoneNumber;

        @Email
        @Size(max = 254)
        String email;

    }
}
