package com.stride.identity.shared.util;

import lombok.experimental.UtilityClass;

/**
 * Plain-language text returned to the user in error responses, for messages used in more than
 * one place by the shared web plumbing. A message used at a single call site stays inline there.
 */
@UtilityClass
public class UserMessages {

    public static final String NOT_FOUND = "Not found.";
    public static final String NO_PERMISSION = "You do not have permission to do this.";
    public static final String INVALID_INPUT = "Some of the information sent is not valid.";
    public static final String SOMETHING_WENT_WRONG = "Something went wrong. Please try again.";
    public static final String WRONG_TYPE_OR_FORMAT = "This value has the wrong type or format.";
    public static final String VALUE_REQUIRED = "This value is required.";
    public static final String SESSION_ENDED = "Your session has ended. Please sign in again.";
    public static final String SERVICE_UNAVAILABLE = "The service is temporarily unavailable. Please try again.";

}
