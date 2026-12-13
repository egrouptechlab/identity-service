package com.stride.identity.staff;

import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

/**
 * One staff account as returned to the back-office staff directory and detail views. Includes
 * global role assignments, the permissions they grant, channel access, sign-in state and who
 * created the account; the phone number is masked before mapping.
 */
@Getter
@Builder
public class StaffResponse {
    private final Long id;
    private final String username;
    private final String firstName;
    private final String middleName;
    private final String lastName;
    private final String email;
    private final String phoneNumberMasked;
    private final String status;
    private final String statusDescription;
    /** Whether repeated failed sign-ins have locked the account right now. */
    private final boolean locked;
    /** Whether the user must change the generated or reset password at next sign-in. */
    private final boolean passwordChangeRequired;
    private final List<Role> roles;
    /** Every permission code the account's active global roles grant, sorted. */
    private final List<String> permissions;
    private final List<Channel> channelAccess;
    /** The administrator who created the account, from its {@code STAFF_CREATED} audit row. */
    private final Actor createdBy;
    private final Instant createdAt;
    private final Instant updatedAt;

    /** A user account that performed a change, with when it happened. */
    @lombok.Value
    @Builder
    public static class Actor {
        Long id;
        String name;
        Instant at;
    }

    /** A global staff role assigned to this account. */
    public record Role(String code, String name) {}

    /** The account's access state for one platform channel. */
    public record Channel(String channel, String status, String statusDescription) {}
}
