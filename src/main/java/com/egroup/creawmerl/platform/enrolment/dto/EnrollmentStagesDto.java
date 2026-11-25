package com.egroup.creawmerl.platform.enrolment.dto;

import java.util.List;

/** Where an enrolment stands in its pipeline, for building its responses: the current stage's code and the skipped and closed stages. */
public record EnrollmentStagesDto(String stageCode, List<String> skippedStageCodes, List<String> closedStageCodes) {
}
