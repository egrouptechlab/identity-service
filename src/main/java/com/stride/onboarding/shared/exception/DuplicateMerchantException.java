package com.stride.onboarding.shared.exception;
import com.stride.onboarding.shared.dto.FieldErrorDto;
import org.springframework.http.HttpStatus;
import java.util.List;

/** Registration number already belongs to a merchant in this country. */
public class DuplicateMerchantException extends ApiException {
    private final long existingId;

    public DuplicateMerchantException(final long existingId) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.DUPLICATE, "A merchant with this registration number already exists.",
                List.of(new FieldErrorDto("registration_number", FieldErrorDto.DUPLICATE, "Already registered in this country.")));
        this.existingId = existingId;
    }

    public long getExistingId() {
        return existingId;
    }
}
