package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.pillars.vawg.model.EnrollmentServicePath;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import com.egroup.creawmerl.pillars.vawg.repository.EnrollmentServicePathRepository;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * The service paths a VAWG survivor is on (counselling, legal, mediation), kept for the enrolment through
 * {@code VawgEnrollmentExtension}. Paths
 * open from the enrolment form's {@code servicePaths} and the app's {@code ADD_PATH}, and all close when the
 * {@code SUPPORT_PLAN} stage is closed. The app's path forms need their path open ({@link #requireOpenPath}).
 * Every call runs in the caller's transaction; each row change is audited by the entity listener.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServicePathService {

    /** The stage whose closing ends every open path. */
    private static final String SUPPORT_PLAN = "SUPPORT_PLAN";
    /** The enrolment form's answer listing the paths to open. */
    private static final String SERVICE_PATHS_ANSWER = "servicePaths";

    private final EnrollmentServicePathRepository pathRepository;

    /** Opens a path per code in {@code answers.servicePaths}; 422 for a code that isn't a VAWG path. */
    public void onEnrolled(final int enrollmentId, final Map<String, Object> answers, final Instant enrolledAt) {
        for (ServicePath path : readServicePaths(answers)) {
            openPath(enrollmentId, path, enrolledAt);
        }
    }

    /** Opens the path, re-opening it when it was closed; 422 for an unknown path, {@code PATH_ALREADY_ACTIVE} when it is open. */
    public void addServicePath(final int enrollmentId, final String pathCode, final Instant occurredAt) {
        ServicePath path = toServicePath(pathCode, "pathCode");
        pathRepository.findByEnrollmentIdAndPathCodeAndDeletedFalse(enrollmentId, path).ifPresentOrElse(
                existing -> reopen(existing, occurredAt),
                () -> openPath(enrollmentId, path, occurredAt));
    }

    /** Closing {@code SUPPORT_PLAN} closes every open path with the stage's outcome. */
    public void onStageClosed(final int enrollmentId, final String stageCode, final String outcomeCode, final Instant occurredAt) {
        if (!SUPPORT_PLAN.equals(stageCode)) return;
        for (EnrollmentServicePath path : findOpenPaths(enrollmentId)) {
            path.setClosedAt(occurredAt);
            path.setCloseOutcomeCode(outcomeCode);
            pathRepository.save(path);
            log.info("[VAWG][ServicePath] path closed with the support plan: enrollmentId={}, path={}, outcomeCode={}", enrollmentId, path.getPathCode(), outcomeCode);
        }
    }

    /** The codes of the enrolment's open paths, in the order they were added. */
    public List<String> findOpenServicePaths(final int enrollmentId) {
        return findOpenPaths(enrollmentId).stream().map(path -> path.getPathCode().name()).toList();
    }

    /** 422 {@code PATH_NOT_ACTIVE} unless the path is open on the enrolment: the app's path forms need it. */
    public void requireOpenPath(final int enrollmentId, final ServicePath path) {
        boolean open = pathRepository.findByEnrollmentIdAndPathCodeAndDeletedFalse(enrollmentId, path)
                .filter(EnrollmentServicePath::isOpen).isPresent();
        if (!open) {
            throw new ValidationException(ErrorCode.PATH_NOT_ACTIVE, "Open the " + path.getLabel().toLowerCase() + " path first.", List.of());
        }
    }

    private List<EnrollmentServicePath> findOpenPaths(final int enrollmentId) {
        return pathRepository.findByEnrollmentIdAndClosedAtIsNullAndDeletedFalseOrderByIdAsc(enrollmentId);
    }

    private void openPath(final int enrollmentId, final ServicePath path, final Instant addedAt) {
        EnrollmentServicePath row = new EnrollmentServicePath();
        row.setEnrollmentId(enrollmentId);
        row.setPathCode(path);
        markAdded(row, addedAt);
        pathRepository.save(row);
        log.info("[VAWG][ServicePath] path opened: enrollmentId={}, path={}", enrollmentId, path);
    }

    /** A closed path opens again, as added now; an open one → 422 {@code PATH_ALREADY_ACTIVE}. */
    private void reopen(final EnrollmentServicePath path, final Instant addedAt) {
        if (path.isOpen()) {
            throw new ValidationException(ErrorCode.PATH_ALREADY_ACTIVE, "This path is already open.", List.of());
        }
        path.setClosedAt(null);
        path.setCloseOutcomeCode(null);
        markAdded(path, addedAt);
        pathRepository.save(path);
        log.info("[VAWG][ServicePath] path reopened: enrollmentId={}, path={}", path.getEnrollmentId(), path.getPathCode());
    }

    private void markAdded(final EnrollmentServicePath path, final Instant addedAt) {
        path.setAddedAt(addedAt);
        path.setAddedBy(CurrentUser.requireId());
    }

    /** The distinct paths in {@code answers.servicePaths}; none when it is missing, 422 when it isn't a list of path codes. */
    private static List<ServicePath> readServicePaths(final Map<String, Object> answers) {
        Object value = answers == null ? null : answers.get(SERVICE_PATHS_ANSWER);
        if (value == null) return List.of();
        if (!(value instanceof Collection<?> codes)) {
            throw ValidationException.field("answers.servicePaths", "List the service paths.");
        }
        return codes.stream().map(code -> toServicePath(code, "answers.servicePaths")).distinct().toList();
    }

    private static ServicePath toServicePath(final Object code, final String field) {
        return Arrays.stream(ServicePath.values()).filter(path -> path.name().equals(code)).findFirst()
                .orElseThrow(() -> ValidationException.field(field, "Use COUNSELLING, LEGAL or MEDIATION."));
    }
}
