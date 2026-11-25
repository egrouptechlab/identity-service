package com.stride.identity.merchant.dto;

import com.stride.identity.merchant.model.KybSubjectType;

import com.stride.identity.merchant.model.DocumentOwnerType;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

/** Full merchant profile. The summary fields appear at the top level of the response. */
@Getter
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class MerchantProfileResponse {
    @JsonUnwrapped private final MerchantRowResponse summary;
    private final String organisationType;
    private final String taxNumber;
    private final String email;
    private final String phoneNumber;
    private final String website;
    private final String statusDescription;
    private final String kybStatusDescription;
    private final Actor kybDecidedBy;
    private final Actor createdBy;
    private final List<Address> addresses;
    private final List<PersonLink> people;
    private final List<Document> documents;
    private final List<Check> checks;

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Actor(Long id, String name, Instant at) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Address(String addressType, String addressLine1, String addressLine2, String city,
                          String region, String postalCode, String countryCode) {}

    @Getter
    @Builder
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class PersonLink {
        private final Long linkId;
        private final Long personId;
        private final String relationship;
        private final String positionTitle;
        private final String firstName;
        private final String middleName;
        private final String lastName;
        private final String idType;
        private final String idNumber;
        private final String phoneNumber;
        private final String email;
    }

    @Getter
    @Builder
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class Document {
        private final Long id;
        private final DocumentOwnerType ownerType;
        private final Long personId;
        private final String ownerName;
        private final String documentType;
        private final String documentNumber;
        private final String mimeType;
        private final long fileSizeBytes;
        private final String status;
        private final String statusDescription;
        private final String uploadedBy;
        private final String reviewedBy;
        private final Instant reviewedAt;
        private final Instant createdAt;
        private final Instant updatedAt;
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Check(Long id, KybSubjectType subjectType, Long subjectId, String subjectName,
                        String provider, String result, String note, String checkedBy, Instant createdAt) {}
}
