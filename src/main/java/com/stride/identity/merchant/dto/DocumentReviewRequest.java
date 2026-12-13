package com.stride.identity.merchant.dto;
import jakarta.validation.constraints.NotBlank;

/** Request to accept or reject an uploaded KYB document. */
public record DocumentReviewRequest(@NotBlank String decision, String reason) {}
