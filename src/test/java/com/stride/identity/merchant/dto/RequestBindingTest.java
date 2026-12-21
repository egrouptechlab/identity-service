package com.stride.identity.merchant.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.stride.identity.auth.dto.CustomerRegistrationRequest;
import com.stride.identity.merchant.model.DocumentOwnerType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Request bodies are immutable builder classes read through {@code @Jacksonized} builders. With the
 * application's strict Jackson settings they still refuse unknown fields and coerced scalars, and
 * their field-level constraints, nested ones included, still validate.
 */
@DisplayName("Request bodies: strict JSON binding and validation through builders")
class RequestBindingTest {

    /** The strict settings from {@code application-local-base.yml} → {@code spring.jackson}. */
    private final ObjectMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES,
                    DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS, DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .findAndAddModules()
            .build();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static final String CAPTURE = """
            {"legalName":"Acme Traders Limited","tradingName":"Acme","organisationType":"LIMITED_COMPANY",
             "registrationNumber":"PVT-1","countryCode":"KE",
             "addresses":[{"addressType":"REGISTERED","addressLine1":"1 Road","city":"%s","countryCode":"KE"}],
             "people":[{"relationship":"DIRECTOR","firstName":"Ann","lastName":"Owner"}]%s}
            """;

    @Test
    @DisplayName("a capture body binds, nested lists included, and is valid")
    void bindsNestedBody() throws Exception {
        MerchantCaptureRequest request = mapper.readValue(CAPTURE.formatted("Nairobi", ""), MerchantCaptureRequest.class);

        assertThat(request.getTradingName()).isEqualTo("Acme");
        assertThat(request.getAddresses()).singleElement().satisfies(address -> assertThat(address.getCity()).isEqualTo("Nairobi"));
        assertThat(request.getPeople().getFirst().getFirstName()).isEqualTo("Ann");
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("an unknown field is refused")
    void refusesUnknownFields() {
        assertThatThrownBy(() -> mapper.readValue(CAPTURE.formatted("Nairobi", ",\"merchantCode\":\"X\""), MerchantCaptureRequest.class))
                .isInstanceOf(UnrecognizedPropertyException.class);
    }

    @Test
    @DisplayName("a nested constraint is reported at its path")
    void validatesNestedFields() throws Exception {
        MerchantCaptureRequest request = mapper.readValue(CAPTURE.formatted(" ", ""), MerchantCaptureRequest.class);

        Set<ConstraintViolation<MerchantCaptureRequest>> violations = validator.validate(request);

        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("addresses[0].city");
    }

    @Test
    @DisplayName("a number sent as a string is refused, not coerced")
    void refusesCoercedScalars() {
        String body = """
                {"ownerType":"ORGANISATION","documentType":"CERT_OF_INCORPORATION",
                 "file":{"url":"https://files.example/1.pdf","mimeType":"application/pdf","sizeBytes":"5"}}
                """;

        assertThatThrownBy(() -> mapper.readValue(body, DocumentUploadRequest.class)).isInstanceOf(MismatchedInputException.class);
    }

    @Test
    @DisplayName("a document upload body binds its file reference")
    void bindsDocumentUpload() throws Exception {
        DocumentUploadRequest request = mapper.readValue("""
                {"ownerType":"ORGANISATION","documentType":"CERT_OF_INCORPORATION",
                 "file":{"url":"https://files.example/1.pdf","mimeType":"application/pdf","sizeBytes":5}}
                """, DocumentUploadRequest.class);

        assertThat(request.getOwnerType()).isEqualTo(DocumentOwnerType.ORGANISATION);
        assertThat(request.getFile().getSizeBytes()).isEqualTo(5L);
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("a customer registration never prints its password")
    void registrationHidesPassword() {
        CustomerRegistrationRequest request = CustomerRegistrationRequest.builder()
                .firstName("Ann").lastName("Customer").email("ann@example.com").idNumber("30000001").password("correct-horse-battery").build();

        assertThat(request.toString()).doesNotContain("correct-horse-battery", "30000001");
    }

    @Test
    @DisplayName("a customer registration needs a phone number, gender, country and ID")
    void registrationRequiresContactAndIdDetails() throws Exception {
        String complete = """
                {"firstName":"Ann","lastName":"Lee","email":"ann@example.com","phoneNumber":"254712345678","gender":"FEMALE",
                 "countryCode":"KE","idType":"NATIONAL_ID","idNumber":"30000001","password":"correct-horse-battery"}""";
        assertThat(validator.validate(mapper.readValue(complete, CustomerRegistrationRequest.class))).isEmpty();

        CustomerRegistrationRequest nameOnly = CustomerRegistrationRequest.builder().firstName("Ann").lastName("Lee")
                .email("ann@example.com").password("correct-horse-battery").build();
        assertThat(validator.validate(nameOnly)).extracting(violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder("phoneNumber", "gender", "countryCode", "idType", "idNumber");
    }
}
