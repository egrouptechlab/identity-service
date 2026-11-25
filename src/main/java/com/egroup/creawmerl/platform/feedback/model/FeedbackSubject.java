package com.egroup.creawmerl.platform.feedback.model;

/**
 * What a rating is about, stored by name in {@code feedback.subject_type}, with its row id in
 * {@code subject_id}. Each lives in its owning module's table; {@code pillarCode} is the pillar it
 * belongs to, or {@code null} when it can be in any pillar.
 */
public enum FeedbackSubject {
    /** An SRHR, WEE, Leadership or VAWG group or community session ({@code activity_session}). */
    ACTIVITY_SESSION(null),
    /** A WEE skills training placement ({@code skilling_training_enrollments}). */
    TRAINING_ENROLLMENT("WEE"),
    /** A VAWG counselling session ({@code vawg_counselling_sessions}). */
    COUNSELLING_SESSION("VAWG"),
    /** A VAWG mediation sitting ({@code vawg_mediation_sessions}). */
    MEDIATION_SESSION("VAWG"),
    /** A VAWG court sitting ({@code vawg_court_sessions}). */
    COURT_SESSION("VAWG"),
    /** A VAWG legal case as a whole ({@code vawg_legal_cases}). */
    LEGAL_CASE("VAWG");

    private final String pillarCode;

    FeedbackSubject(final String pillarCode) {
        this.pillarCode = pillarCode;
    }

    /** The pillar this subject belongs to, or {@code null} for any pillar. */
    public String pillarCode() {
        return pillarCode;
    }
}
