package com.egroup.creawmerl.platform.people.dto;

import com.egroup.creawmerl.platform.people.model.ProfessionType;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.List;

/**
 * A {@code partner_professional} row, with contacts in full for callers with global {@code READ};
 * {@code affiliated_institution_name} and {@code service_codes} are derived.
 */
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class PartnerProfessionalResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    private final String statusDescription;

    @JsonProperty("is_deleted")
    private final boolean deleted;

    private final String firstName;

    private final String middleName;

    private final String lastName;

    private final ProfessionType professionType;

    private final String serviceDescription;

    private final Integer affiliatedInstitutionId;

    private final String affiliatedInstitutionName;

    private final String phoneNumber;

    private final String email;

    private final String notes;

    private final String organisationName;

    private final String title;

    private final Integer countyId;

    private final List<String> serviceCodes;
}
