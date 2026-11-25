package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.GraduationDto;
import com.egroup.creawmerl.platform.enrolment.dto.ProgressDto;
import com.egroup.creawmerl.shared.exception.ValidationException;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A pillar module's part in its enrolments, which {@code enrolment} can't hold itself: those modules sit
 * above it. {@code vawg} keeps the service paths, {@code wee} the graduation, and each pillar module its
 * progress figures and register fields. A module implements this for its pillar code, and every call runs in the enrolment's
 * transaction. The defaults are for a pillar that has none of these parts.
 */
public interface PillarEnrollmentExtension {

    /** The code of the pillar this extension serves ({@code VAWG}). */
    String pillarCode();

    /** A new enrolment in the pillar, with its form answers: VAWG opens a service path per {@code answers.servicePaths} code. */
    default void onEnrolled(final int enrollmentId, final Map<String, Object> answers, final Instant enrolledAt) {
    }

    /** Opens the service path; 422 for an unknown path, {@code PATH_ALREADY_ACTIVE} when it is open. */
    default void addServicePath(final int enrollmentId, final String pathCode, final Instant occurredAt) {
        throw ValidationException.field("pathCode", NO_SERVICE_PATHS);
    }

    /** A stage was closed with {@code outcomeCode}: VAWG closes every open path when it is {@code SUPPORT_PLAN}. */
    default void onStageClosed(final int enrollmentId, final String stageCode, final String outcomeCode, final Instant occurredAt) {
    }

    /** The codes of the enrolment's open service paths. */
    default List<String> findOpenServicePaths(final int enrollmentId) {
        return List.of();
    }

    /** The enrolment's graduation, or {@code null}. */
    default GraduationDto findGraduation(final int enrollmentId) {
        return null;
    }

    /** The enrolment's progress figures. */
    default List<ProgressDto> findProgress(final int enrollmentId) {
        return List.of();
    }

    /**
     * The pillar's own fields on each register row ({@code /pillars/:pillar/enrolments}), by enrolment id, keyed by
     * their JSON names: VAWG's counselling, legal-case and mediation summary.
     */
    default Map<Integer, Map<String, Object>> findRegisterFields(final Collection<Integer> enrollmentIds) {
        return Map.of();
    }

    /**
     * Ids of this pillar's enrolments whose latest value of a pillar-specific risk concept is one of
     * {@code levels} (VAWG: risk level); a pillar without one matches nothing.
     */
    default Set<Integer> findEnrollmentIdsWithRiskLevel(final Set<String> levels) {
        return Set.of();
    }

    /** The refusal of a path for a pillar without service paths. */
    String NO_SERVICE_PATHS = "This programme has no service paths.";
}
