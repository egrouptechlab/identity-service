package com.egroup.creawmerl.platform.documents.dto;

import com.egroup.creawmerl.platform.documents.model.RequiredDocumentStatus;

/** A required document of an enrolment and where it stands. */
public record RequiredDocumentResponseDto(String documentType, RequiredDocumentStatus status) {
}
