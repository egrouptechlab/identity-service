package com.stride.identity.user.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** User phone numbers are stored as E.164 digits without "+": country code first. */
@DisplayName("User phone numbers: digits with the country code")
class PhoneNumberFormatTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private UserCreateRequest backOffice(String phone) {
        return UserCreateRequest.builder().firstName("Ann").lastName("Admin").username("ann.admin")
                .email("ann@example.com").phoneNumber(phone).build();
    }

    private MerchantUserCreateRequest merchantUser(String phone) {
        return MerchantUserCreateRequest.builder().firstName("Ann").lastName("User").email("ann@example.com")
                .phoneNumber(phone).roles(List.of("MERCHANT_VIEWER")).build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"254712345678", "256712345678"})
    @DisplayName("country-code digits are accepted")
    void acceptsCountryCodeDigits(String phone) {
        assertThat(validator.validate(backOffice(phone))).isEmpty();
        assertThat(validator.validate(merchantUser(phone))).isEmpty();
        assertThat(validator.validate(UserUpdateRequest.builder().phoneNumber(phone).updatedAt(Instant.EPOCH).build()))
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0712345678", "+254712345678", "254 712 345 678"})
    @DisplayName("a local, plus-prefixed or spaced number is refused")
    void refusesOtherForms(String phone) {
        assertThat(validator.validate(backOffice(phone)))
                .singleElement()
                .satisfies(violation -> assertThat(violation.getMessage()).contains("country code"));
        assertThat(validator.validate(merchantUser(phone))).hasSize(1);
        assertThat(validator.validate(UserUpdateRequest.builder().phoneNumber(phone).updatedAt(Instant.EPOCH).build()))
                .hasSize(1);
    }

    @Test
    @DisplayName("an edit or merchant user without a phone stays valid")
    void phoneStaysOptionalWhereItWas() {
        assertThat(validator.validate(merchantUser(null))).isEmpty();
        assertThat(validator.validate(UserUpdateRequest.builder().updatedAt(Instant.EPOCH).build())).isEmpty();
    }
}
