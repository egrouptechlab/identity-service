package com.egroup.creawmerl.shared.util;

/**
 * Plain-language text returned to the user in error responses, for messages used in more than one
 * place. Most users are field and back-office staff, so the wording is short and free of internal
 * jargon: entity, field and status names and ids stay in the logs. A message used at a single call
 * site stays inline there.
 */
public final class UserMessages {

    // ---- general
    public static final String NOT_FOUND = "Not found.";
    public static final String NO_PERMISSION = "You do not have permission to do this.";
    public static final String SESSION_ENDED = "Your session has ended. Please sign in again.";
    public static final String INVALID_INPUT = "Some of the information sent is not valid.";
    public static final String SOMETHING_WENT_WRONG = "Something went wrong. Please try again.";

    // ---- request validation
    public static final String REQUIRED = "Required.";
    public static final String VALUE_REQUIRED = REQUIRED;
    public static final String NOT_AN_ALLOWED_VALUE = "This value is not allowed.";
    public static final String QUERY_PARAMETER_NOT_ACCEPTED = "This query parameter is not accepted.";
    public static final String TOO_LONG = "Too long.";
    /** Filled in by the validator from the {@code @Size} limit: "At most 80 characters." */
    public static final String AT_MOST_MAX_CHARACTERS = "At most {max} characters.";
    public static final String PAGE_OUT_OF_RANGE = "Page must be from 1 to 1000000.";
    public static final String PAGE_SIZE_OUT_OF_RANGE = "Page size must be from 1 to 100.";
    public static final String WRONG_TYPE_OR_FORMAT = "This value has the wrong type or format.";
    public static final String UNKNOWN_INCLUDE = "Unknown include.";
    public static final String NOT_A_VALID_ID = "Not a valid id.";
    public static final String NOT_A_VALID_CHALLENGE = "Not a valid challenge.";
    public static final String ENTER_EMAIL = "Enter your email.";
    public static final String ENTER_VALID_EMAIL = "Enter a valid email.";
    public static final String ENTER_CODE = "Enter the code.";
    public static final String ENTER_SIX_DIGIT_CODE = "Enter the 6-digit code.";
    public static final String USERNAME_FORMAT = "Use 3 to 60 letters, digits, dots, dashes or underscores.";
    public static final String PHONE_FORMAT = "Enter a phone number of 9 to 12 digits.";
    public static final String UPPER_SNAKE_CASE_FORMAT = "Use UPPER_SNAKE_CASE.";
    public static final String NAME_REQUIRED = "Name is required.";
    public static final String NAME_NOT_EMPTY = "Name can't be empty.";
    public static final String CODE_REQUIRED = "Code is required.";
    public static final String CHOOSE_ROLE = "Choose a role.";

    // ---- auth
    public static final String DELIVERY_FAILED = "We could not send your code. Please try again.";
    public static final String INVALID_CODE = "This code is invalid or has expired.";

    // ---- user management
    public static final String USERNAME_TAKEN = "This username is already taken.";
    public static final String EMAIL_TAKEN = "This email is already used by another account.";
    public static final String CHOOSE_ACTIVE_ROLE = "Choose an active role.";
    public static final String SYSTEM_ROLE_LOCKED = "System roles can't be changed.";

    // ---- contacts and participants
    public static final String CONTACT_PHONE_FORMAT = "Use digits, spaces and + - ( ), 3 to 30 characters.";
    public static final String NOT_MASKED_VALUE = "Send the full value, not a masked one.";
    public static final String BIRTH_DATE_IN_PAST = "The date of birth must be in the past.";
    public static final String ID_NUMBER_TAKEN = "A participant with this ID number is already registered.";

    // ---- referrals
    public static final String REFERRAL_ANSWERED = "This referral has already been answered.";

    private UserMessages() {
    }
}
