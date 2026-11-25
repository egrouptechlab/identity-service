package com.egroup.creawmerl.platform.enrolment.dto;

import java.util.List;

/** What the pillar's own module adds to an enrolment: open service paths, graduation and progress. */
public record PillarPartsDto(List<String> servicePaths, GraduationDto graduation, List<ProgressDto> progress) {
}
