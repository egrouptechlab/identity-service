package com.egroup.creawmerl.platform.enrolment.model;

/**
 * Where a stage event stands in the portal's review, stored by name in
 * {@code participant_stage_event.stage_event_status}: every event starts {@code RECORDED}, and a reviewer
 * marks a field submission {@code VERIFIED} or {@code DISPUTED}.
 */
public enum StageEventStatus {
    RECORDED,
    VERIFIED,
    DISPUTED
}
