package com.egroup.creawmerl.platform.enrolment.dto;

import java.util.Map;

/** The names a page of field submissions shows, by id: pillars, participants, organisations, stages and the staff who recorded them. */
public record SubmissionNamesDto(Map<Integer, String> pillarNames, Map<Integer, String> participantNames,
                                 Map<Integer, String> organisationNames, Map<Integer, String> stageNames,
                                 Map<Integer, String> userNames) {
}
