package com.stride.identity.merchant.dto;

import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

/**
 * One merchant-specific membership, distinct from the user's shared sign-in account. {@code id}
 * identifies the {@code organisation_user} link; roles and membership status are merchant-scoped,
 * while account status and lockout belong to the shared account. Ownership and creator are derived.
 */
@Getter
@Builder
public class MerchantUserResponse {
    private final Long id;
    private final Long userAccountId;
    private final Long personId;
    private final String username;
    private final String firstName;
    private final String middleName;
    private final String lastName;
    private final String email;
    private final String phoneNumber;
    private final String jobTitle;
    private final String status;
    private final String statusDescription;
    private final String accountStatus;
    private final String accountStatusDescription;
    private final boolean locked;
    /** The user's {@code MERCHANT_PORTAL} channel access status; null when never granted. */
    private final String portalAccessStatus;
    private final String portalAccessStatusDescription;
    private final boolean passwordChangeRequired;
    private final boolean owner;
    private final CreatedBy createdBy;
    private final List<String> roles;
    /** Every permission code the user's roles at this merchant grant, sorted. */
    private final List<String> permissions;
    private final Instant createdAt;
    private final Instant updatedAt;

    /** The back-office user who added this user, when the audit actor is still available. */
    public record CreatedBy(Long id, String name, Instant at) {}
}
