package com.egroup.creawmerl.platform.documents.dto;

import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

/**
 * A document, in the camelCase shape the legal-case, mediation-case and field-submission document
 * routes use — unlike the module's own snake_case {@link DocumentResponseDto}, matching the casing
 * of the routes it's nested under (mirrors {@code reporting.dto.ReportDocumentResponseDto} for the
 * same reason on {@code /reports}).
 */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PortalDocumentResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final String statusDescription;
    private final boolean deleted;
    private final DocumentOwnerType ownerType;
    private final Integer ownerId;
    private final Integer participantId;
    private final String documentType;
    private final Integer pageCount;
    private final VerificationStatus verificationStatus;
    private final Integer capturedBy;
    private final Integer verifiedBy;
    private final Instant verifiedAt;
    private final String fileUrl;
}
