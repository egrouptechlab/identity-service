package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

/** One merchant user as the portal shows it. {@code id} is the {@code organisation_user} link. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Getter
@Builder
public class MerchantUserResponse {
    private final Long id;
    private final Long userAccountId;
    private final Long personId;
    private final String firstName;
    private final String middleName;
    private final String lastName;
    private final String email;
    private final String phoneNumber;
    private final String jobTitle;
    private final String status;
    private final String statusDescription;
    private final String accountStatus;
    private final boolean locked;
    private final boolean passwordChangeRequired;
    private final boolean owner;
    private final List<String> roles;
    private final Instant createdAt;
    private final Instant updatedAt;
}
