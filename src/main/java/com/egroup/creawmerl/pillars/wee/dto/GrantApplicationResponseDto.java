package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.dto.GrantReportResponseDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * A grant application as the portal reads it, with its project, applicant and step names. The award,
 * payments, reports and documents come only when {@code include} asks for them.
 */
@Getter
@Builder
public class GrantApplicationResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final GrantApplicationStatus status;
    private final String statusDescription;
    private final Integer projectId;
    private final String projectName;
    private final Integer projectPillarId;
    private final Integer participantId;
    private final String participantName;
    private final Integer organisationId;
    private final String organisationName;
    private final Integer enrollmentId;
    private final BigDecimal requestedAmount;
    private final String notes;
    private final String clientId;
    /** 0 for ACTIVE up to 3 for APPROVED; {@code null} once declined. */
    private final Integer stageIndex;
    private final Integer preparedBy;
    private final Instant preparedAt;
    private final Integer reviewedBy;
    private final Instant reviewedAt;
    private final Integer approvedBy;
    private final Instant approvedAt;
    /** The award reports are filed against, once approved. */
    private final Integer reportingAwardId;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final GrantAwardResponseDto award;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<GrantDisbursementResponseDto> disbursements;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<GrantReportResponseDto> reports;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<DocumentResponseDto> documents;
}
