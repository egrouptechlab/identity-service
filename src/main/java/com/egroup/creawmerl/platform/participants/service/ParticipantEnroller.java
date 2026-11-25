package com.egroup.creawmerl.platform.participants.service;

/**
 * Enrols a participant registered on the portal in one pillar, in the registration's transaction
 * ({@code enrolInPillarId}). Declared here and implemented by {@code enrolment}, which depends on this
 * module, so the two never depend on each other.
 */
public interface ParticipantEnroller {

    /** Enrols the participant as a portal intake; 422 {@code ALREADY_ENROLLED} when they already are. */
    void enrolFromRegistration(int participantId, int pillarId);
}
