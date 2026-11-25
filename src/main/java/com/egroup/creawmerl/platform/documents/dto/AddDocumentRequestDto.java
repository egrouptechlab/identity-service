package com.egroup.creawmerl.platform.documents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A portal upload against an owner the route path already names. */
public record AddDocumentRequestDto(@NotBlank @Size(max = 60) String documentType, @NotBlank @Size(max = 500) String fileUrl) {
}
