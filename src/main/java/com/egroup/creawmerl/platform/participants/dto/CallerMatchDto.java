package com.egroup.creawmerl.platform.participants.dto;

/**
 * The answer to "who is calling?": the match, the participant when there is exactly one, and whether the
 * calling phone is the one on their record. Never names, ID numbers or dates of birth.
 */
public record CallerMatchDto(CallerMatch match, Integer participantId, boolean ownPhone) {

    /** No eligible participant. */
    public static final CallerMatchDto NONE = new CallerMatchDto(CallerMatch.NONE, null, false);
}
