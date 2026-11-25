package com.egroup.creawmerl.platform.usermanagement.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

/**
 * The {@code user} object of {@code GET /auth/me}: a {@code snake_case} table row, the only one the
 * field app reads, with the signed-in user's own contact details unmasked and no
 * {@code password_hash}. Fields as in the mobile contract's example.
 */
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class ProfileUserResponseDto {

    private final Integer id;

    private final String firstName;

    private final String middleName;

    private final String lastName;

    private final String username;

    private final String email;

    private final String phoneNumber;

    private final String title;

    private final boolean offlineSavingAllowed;

    private final boolean passwordChangeRequired;

    private final String status;
}
