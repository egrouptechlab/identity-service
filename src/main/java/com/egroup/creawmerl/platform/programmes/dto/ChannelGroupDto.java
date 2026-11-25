package com.egroup.creawmerl.platform.programmes.dto;

/** A group a participant currently belongs to, for the channels: name, type and the membership's status. */
public record ChannelGroupDto(Integer groupId, Integer pillarId, String name, String typeCode, String typeName, String status) {
}
