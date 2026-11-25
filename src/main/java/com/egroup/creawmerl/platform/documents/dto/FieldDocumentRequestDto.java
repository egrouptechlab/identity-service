package com.egroup.creawmerl.platform.documents.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * One document a field create brings (mobile contract, Documents). The app uploads the file itself and
 * sends its {@code fileUrl}; a document marked {@code deferred} is added later on the portal and has no URL yet.
 */
public record FieldDocumentRequestDto(
        @NotBlank(message = UserMessages.REQUIRED) @Pattern(regexp = ValidationPatterns.UPPER_SNAKE_CODE, message = "Use a document type code, such as CONSENT_FORM.") String documentType,
        @PositiveOrZero(message = UserMessages.WRONG_TYPE_OR_FORMAT) Integer pages,
        Boolean deferred,
        @Size(max = 500, message = UserMessages.AT_MOST_MAX_CHARACTERS) String fileUrl) {

    public boolean isDeferred() {
        return Boolean.TRUE.equals(deferred);
    }
}
