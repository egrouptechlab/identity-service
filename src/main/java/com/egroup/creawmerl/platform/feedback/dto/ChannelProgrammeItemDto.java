package com.egroup.creawmerl.platform.feedback.dto;

/**
 * A programme the caller can give feedback on: an enrolment ({@code ENROLMENT}) or a group ({@code GROUP}), with
 * its neutral label code for the menu and its descriptive fields.
 */
public record ChannelProgrammeItemDto(String ref, String kind, String pillarCode, String labelCode, String name, String typeCode,
                                      String typeName, String status) {
}
