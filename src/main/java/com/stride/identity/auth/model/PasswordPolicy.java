package com.stride.identity.auth.model;

import lombok.experimental.UtilityClass;

/** Length limits for a password a person chooses, shared by request validation and the password-change rules. */
@UtilityClass
public class PasswordPolicy {
    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;
}
