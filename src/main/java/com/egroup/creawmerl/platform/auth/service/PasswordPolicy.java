package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.experimental.UtilityClass;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Task 01's password policy: at least 10 characters with upper case, lower case, a digit and a
 * symbol. At most 72 bytes, because BCrypt ignores anything longer.
 */
@UtilityClass
public class PasswordPolicy {

    static final int MIN_LENGTH = 10;
    static final int MAX_BYTES = 72;
    static final String MESSAGE = "Use at least 10 characters, with upper and lower case letters, a number and a symbol.";

    /**
     * @param field the request field named in the error, so the form can mark it
     * @throws ValidationException 422 {@code PASSWORD_TOO_WEAK} when the password breaks the policy
     */
    public void validate(final String password, final String field) {
        boolean ok = password != null
                && password.length() >= MIN_LENGTH
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES
                && password.chars().anyMatch(Character::isUpperCase)
                && password.chars().anyMatch(Character::isLowerCase)
                && password.chars().anyMatch(Character::isDigit)
                && password.chars().anyMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c));
        if (!ok) {
            throw new ValidationException(ErrorCode.PASSWORD_TOO_WEAK, MESSAGE,
                    List.of(new FieldErrorDto(field, "PASSWORD_TOO_WEAK", MESSAGE)));
        }
    }
}
