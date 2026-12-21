package com.stride.identity.merchant.dto;

import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import com.stride.identity.merchant.model.DocumentOwnerType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * {@code POST /merchants/{id}/documents}. The portal uploads the file to document storage itself
 * and sends only where it is: this service never receives or stores file bytes.
 */
@Value
@Builder
@Jacksonized
public class DocumentUploadRequest {
    @NotNull
    DocumentOwnerType ownerType;
    Long personId;
    @NotBlank
    @Size(max = 40)
    String documentType;
    @Size(max = 40)
    String documentNumber;
    @NotNull
    @Valid
    FileReference file;

    public static final int MAX_FILE_BYTES = 10_485_760;
    public static final int MAX_URL_LENGTH = 500;

    /** The uploaded file: its HTTPS URL and what the portal knows about it. */
    @Value
    @Builder
    @Jacksonized
    public static class FileReference {
        @NotBlank
        @Size(max = MAX_URL_LENGTH)
        @Pattern(regexp = "https://\\S+")
        String url;
        @NotBlank
        String mimeType;
        @NotNull
        @Min(1)
        @Max(MAX_FILE_BYTES)
        Long sizeBytes;
    }
}
