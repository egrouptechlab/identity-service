package com.stride.identity.platform.reference;

import lombok.experimental.UtilityClass;

/** Status values persisted across merchant, document, user, and API client tables. */
@UtilityClass
public class StatusCodes {
    public static final String PENDING = "PENDING";
    public static final String ACTIVE = "ACTIVE";
    public static final String SUSPENDED = "SUSPENDED";
    public static final String REJECTED = "REJECTED";
    public static final String REVOKED = "REVOKED";
    public static final String UPLOADED = "UPLOADED";
    public static final String ACCEPTED = "ACCEPTED";

}
