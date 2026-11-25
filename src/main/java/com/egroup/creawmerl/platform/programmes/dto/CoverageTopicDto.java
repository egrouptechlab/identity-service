package com.egroup.creawmerl.platform.programmes.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

/** A planned topic and its sessions; {@code topicId} is null for a WEE training topic. */
@Getter
@Builder
public class CoverageTopicDto {
    private final Integer topicId;
    private final String name;
    private final int sequenceNo;
    private final long sessions;
    private final LocalDate lastDelivered;
}
