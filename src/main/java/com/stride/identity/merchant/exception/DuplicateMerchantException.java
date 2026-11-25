package com.stride.identity.merchant.exception;

import com.stride.identity.shared.dto.FieldErrorDto;
import com.stride.identity.shared.exception.ApiException;
import com.stride.identity.shared.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 422 {@code DUPLICATE}: the registration number already belongs to a merchant in this country. Returns its id. */
public class DuplicateMerchantException extends ApiException {

    private final long existingId;

    public DuplicateMerchantException(final long existingId) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.DUPLICATE, "A merchant with this registration number already exists.",
                List.of(new FieldErrorDto("registration_number", FieldErrorDto.DUPLICATE, "Already registered in this country.")),
                Map.of("id", existingId));
        this.existingId = existingId;
    }

    public long getExistingId() {
        return existingId;
    }
}
