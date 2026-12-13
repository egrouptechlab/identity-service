package com.stride.identity.staff;

import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

/**
 * One staff account as returned to the back-office staff directory and detail views. Includes
 * global role assignments and channel access; the phone number is masked before mapping.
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
    private final List<Role> roles;
    private final List<Channel> channelAccess;
    private final Instant createdAt;
    private final Instant updatedAt;

    /** A global staff role assigned to this account. */
    public record Role(String code, String name) {}

    /** The account's access state for one platform channel. */
    public record Channel(String channel, String status, String statusDescription) {}
}
