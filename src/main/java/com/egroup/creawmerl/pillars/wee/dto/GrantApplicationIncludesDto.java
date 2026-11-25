package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.dto.GrantReportResponseDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;

import java.util.List;

/** What {@code include} asked for on one application; each part is {@code null} when it wasn't asked for. */
public record GrantApplicationIncludesDto(GrantAwardResponseDto award, List<GrantDisbursementResponseDto> disbursements,
                                          List<GrantReportResponseDto> reports, List<DocumentResponseDto> documents) {

    public static final GrantApplicationIncludesDto NONE = new GrantApplicationIncludesDto(null, null, null, null);
}
