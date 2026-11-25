package com.egroup.creawmerl.platform.documents.dto;

import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

/**
 * A {@code document} row. {@code file_url} is set only on a download, so the file is never reached
 * without its {@code DOWNLOAD} audit row.
 */
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class DocumentResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    private final String statusDescription;

    @JsonProperty("is_deleted")
    private final boolean deleted;

    private final DocumentOwnerType ownerType;

    private final Integer ownerId;

    private final Integer participantId;

    private final String documentType;

    private final Integer pageCount;

    @JsonProperty("is_deferred")
    private final boolean deferred;

    private final VerificationStatus verificationStatus;

    private final Integer capturedBy;

    private final Integer verifiedBy;

    private final Instant verifiedAt;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final String fileUrl;
}
