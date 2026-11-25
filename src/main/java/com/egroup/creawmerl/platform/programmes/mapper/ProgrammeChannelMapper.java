package com.egroup.creawmerl.platform.programmes.mapper;

import com.egroup.creawmerl.platform.programmes.dto.AttendedSessionDto;
import com.egroup.creawmerl.platform.programmes.dto.ChannelGroupDto;
import com.egroup.creawmerl.platform.programmes.model.ActivitySession;
import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroup;
import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroupMember;
import org.springframework.stereotype.Component;

/** Shapes groups and attended sessions for the channels: names and types, never notes, summaries or facilitators. */
@Component
public class ProgrammeChannelMapper {

    public ChannelGroupDto toGroupDto(final ProgrammeGroup group, final ProgrammeGroupMember membership, final String typeName) {
        return new ChannelGroupDto(group.getId(), group.getPillarId(), group.getName(), group.getTypeCode(), typeName,
                membership.getStatus());
    }

    /** A session, with its group (or {@code null}) and the activity type and topic names already looked up. */
    public AttendedSessionDto toAttendedDto(final ActivitySession session, final ProgrammeGroup group, final String activityTypeName,
                                            final String topicName) {
        return new AttendedSessionDto(session.getId(), session.getPillarId(), session.getEnrollmentId(), session.getSessionDate(),
                session.getStatus(), session.getGroupId(), group == null ? null : group.getName(),
                group == null ? null : group.getTypeCode(), activityTypeName, topicName, session.getVenue());
    }
}
