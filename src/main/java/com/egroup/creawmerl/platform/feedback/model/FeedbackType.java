package com.egroup.creawmerl.platform.feedback.model;

/**
 * What a piece of participant feedback is, stored by name in {@code feedback.feedback_type}. Each type
 * says whether it takes a 1–5 rating, needs an identified participant, and gets a follow-up.
 */
public enum FeedbackType {
    /** "How satisfied are you?" about a programme or group: 1 very satisfied … 5 not at all. */
    PROGRAMME_FEEDBACK(true, true, false),
    /** A training or session rated 1–5, 5 best. */
    SESSION_RATING(true, true, false),
    /** A problem getting a service; staff follow it up. */
    ACCESS_CHALLENGE(false, false, true),
    /** A request for CREAW to call back; staff follow it up. */
    FOLLOW_UP_REQUEST(false, false, true),
    /** A partner facility rated 1–5, 5 best. */
    FACILITY_EXPERIENCE(true, false, false);

    private final boolean rated;
    private final boolean participantRequired;
    private final boolean followedUp;

    FeedbackType(final boolean rated, final boolean participantRequired, final boolean followedUp) {
        this.rated = rated;
        this.participantRequired = participantRequired;
        this.followedUp = followedUp;
    }

    /** Whether it carries a 1–5 rating (required when so, refused otherwise). */
    public boolean isRated() {
        return rated;
    }

    /** Whether only an identified participant may send it, because it lists their own programmes. */
    public boolean isParticipantRequired() {
        return participantRequired;
    }

    /** Whether staff follow it up, and whether it may carry a call-back number. */
    public boolean isFollowedUp() {
        return followedUp;
    }
}
