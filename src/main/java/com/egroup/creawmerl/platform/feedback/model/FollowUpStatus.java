package com.egroup.creawmerl.platform.feedback.model;

/**
 * Where a follow-up stands, stored by name in {@code feedback_follow_up.status}. It only moves forward
 * (later constants), and {@link #CLOSED} is final.
 */
public enum FollowUpStatus {
    NEW,
    IN_PROGRESS,
    RESOLVED,
    CLOSED;

    /** Whether the follow-up is still waiting for staff. */
    public boolean isOpen() {
        return this == NEW || this == IN_PROGRESS;
    }
}
