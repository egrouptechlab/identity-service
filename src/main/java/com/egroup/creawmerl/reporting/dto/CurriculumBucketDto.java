package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CurriculumBucketDto {
    private final String label;
    private final long count;
}
