package com.stride.identity.platform.reference;

/** Status values persisted across merchant, document, user, and API client tables. */
public final class StatusCodes {
    public static final String PENDING = "PENDING";
    public static final String ACTIVE = "ACTIVE";
    public static final String SUSPENDED = "SUSPENDED";
    public static final String REJECTED = "REJECTED";
    public static final String REVOKED = "REVOKED";
    public static final String UPLOADED = "UPLOADED";
    public static final String ACCEPTED = "ACCEPTED";

    private StatusCodes() {}
}
