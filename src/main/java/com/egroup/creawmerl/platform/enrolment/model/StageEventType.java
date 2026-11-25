package com.egroup.creawmerl.platform.enrolment.model;

/**
 * What a stage event did, stored by name in {@code participant_stage_event.event_type}: {@code ADVANCE}
 * reached a stage; the others are the field app's stage events (mobile contract, Stage moves).
 */
public enum StageEventType {
    ADVANCE,
    SKIP,
    UNDO_SKIP,
    ADD_PATH,
    CLOSE_STAGE
}
