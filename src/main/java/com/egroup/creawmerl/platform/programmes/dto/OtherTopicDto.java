package com.egroup.creawmerl.platform.programmes.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
public class OtherTopicDto {
    private final String name;
    private final long sessions;
    private final LocalDate lastDelivered;
}
