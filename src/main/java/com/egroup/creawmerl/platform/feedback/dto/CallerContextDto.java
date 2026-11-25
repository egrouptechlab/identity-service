package com.egroup.creawmerl.platform.feedback.dto;

import java.time.Instant;
import java.util.List;

/** What the channels service needs about an identified caller (channel API, Context). */
public record CallerContextDto(Integer countyId, List<ChannelProgrammeItemDto> programmes, List<ChannelSessionItemDto> sessions,
                               Instant generatedAt) {
}
