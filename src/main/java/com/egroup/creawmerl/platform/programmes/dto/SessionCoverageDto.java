package com.egroup.creawmerl.platform.programmes.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** One active activity type, or a WEE training module ({@code activityTypeId} null), with its planned topics' delivery. */
@Getter
@Builder
public class SessionCoverageDto {
    private final Integer activityTypeId;
    private final String name;
    private final List<CoverageTopicDto> topics;
    /** Sessions of the type with no curriculum topic, by their content summary. */
    private final List<OtherTopicDto> otherTopics;
}
