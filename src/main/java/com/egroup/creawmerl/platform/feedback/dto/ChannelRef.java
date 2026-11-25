package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;

/**
 * What a context item's opaque ref stands for, kept in the backend next to the caller token: an enrolment, a
 * group, or a rated subject, with the pillar it belongs to. The channels service only ever sees the ref.
 */
public record ChannelRef(Kind kind, FeedbackSubject subjectType, Integer id, Integer pillarId, Integer enrollmentId,
                         Integer programmeGroupId) {

    /** What the ref points at. */
    public enum Kind { ENROLMENT, GROUP, SUBJECT }

    public static ChannelRef enrolment(final int enrollmentId, final int pillarId) {
        return new ChannelRef(Kind.ENROLMENT, null, enrollmentId, pillarId, enrollmentId, null);
    }

    public static ChannelRef group(final int groupId, final int pillarId) {
        return new ChannelRef(Kind.GROUP, null, groupId, pillarId, null, groupId);
    }

    public static ChannelRef subject(final FeedbackSubject subjectType, final int id, final int pillarId, final Integer enrollmentId,
                                     final Integer programmeGroupId) {
        return new ChannelRef(Kind.SUBJECT, subjectType, id, pillarId, enrollmentId, programmeGroupId);
    }
}
