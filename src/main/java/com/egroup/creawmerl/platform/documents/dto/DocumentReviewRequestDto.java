package com.egroup.creawmerl.platform.documents.dto;

import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import jakarta.validation.constraints.NotNull;

public record DocumentReviewRequestDto(@NotNull VerificationStatus verificationStatus) {
}
