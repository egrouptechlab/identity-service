package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;

import java.util.Map;

/** The projects and applicant names a page of applications shows, looked up once for the page. */
public record GrantApplicationNamesDto(Map<Integer, ProjectSnapshotDto> projects, Map<Integer, String> participants,
                                       Map<Integer, String> organisations) {
}
