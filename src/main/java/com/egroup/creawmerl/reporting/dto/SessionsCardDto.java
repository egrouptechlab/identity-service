package com.egroup.creawmerl.reporting.dto;

import com.egroup.creawmerl.platform.programmes.dto.SessionCoverageDto;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class SessionsCardDto {
    private final String period;
    private final SessionSummaryDto summary;
    private final List<SessionCoverageDto> coverage;
}
