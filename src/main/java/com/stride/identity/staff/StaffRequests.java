package com.stride.identity.staff;

import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Validated bodies for staff administration: account creation, profile and status changes, global
 * role assignment, and back-office channel access.
 */
public final class StaffRequests {
    private StaffRequests() {}

    @Value

    @Builder

    @Jacksonized

    public static class Create {

        @NotBlank @Size(max = 80) String firstName;

        @Size(max = 80) String middleName;

        @NotBlank @Size(max = 80) String lastName;

        @NotBlank @Pattern(regexp = "[a-z0-9][a-z0-9._-]{2,59}") String username;

        @NotBlank @Email @Size(max = 254) String email;

        @NotBlank String phoneNumber;

    }

    @Value

    @Builder

    @Jacksonized

    public static class Update {

        @Size(max = 80) String firstName;

        @Size(max = 80) String middleName;

        @Size(max = 80) String lastName;

        @Email @Size(max = 254) String email;

        String phoneNumber;

        @NotNull Instant updatedAt;

    }

    @Value

    @Builder

    @Jacksonized

    public static class Status {

        @NotBlank String status;

        @NotBlank String reason;

        @NotNull Instant updatedAt;

    }

    @Value

    @Builder

    @Jacksonized

    public static class Role {

        @NotBlank String roleCode;

    }

    @Value

    @Builder

    @Jacksonized

    public static class Channel {

        @NotBlank String channel;

        @NotBlank String status;

        @NotBlank String reason;

    }

    @Value

    @Builder

    @Jacksonized

    public static class ResetCredentials {

        @NotBlank String reason;

        @NotNull Instant updatedAt;

    }
}
