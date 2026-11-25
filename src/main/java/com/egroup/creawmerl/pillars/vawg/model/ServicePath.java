package com.egroup.creawmerl.pillars.vawg.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * A service a VAWG survivor receives, opened on the enrolment ({@code vawg_enrollment_service_paths.path_code})
 * and served as {@code VAWG_SERVICE_PATH} in {@code /references}. The app's counselling, legal and mediation
 * forms need their path open.
 */
@Getter
@RequiredArgsConstructor
public enum ServicePath {
    COUNSELLING("Counselling"),
    LEGAL("Legal"),
    MEDIATION("Mediation");

    /** The name shown in {@code /references}. */
    private final String label;
}
