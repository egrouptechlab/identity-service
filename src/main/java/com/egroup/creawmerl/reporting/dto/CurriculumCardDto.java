package com.egroup.creawmerl.reporting.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class CurriculumCardDto {
    private final long participants;
    private final List<CurriculumBucketDto> buckets;
    private final long behind;
}
