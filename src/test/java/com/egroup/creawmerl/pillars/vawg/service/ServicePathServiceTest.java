package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.pillars.vawg.model.EnrollmentServicePath;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import com.egroup.creawmerl.pillars.vawg.repository.EnrollmentServicePathRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Service paths: opened on enrolment and by ADD_PATH, closed with SUPPORT_PLAN, required by path forms")
class ServicePathServiceTest {

    private static final int ENROLLMENT = 1;
    private static final int CALLER = 6;
    private static final Instant NOW = Instant.parse("2026-10-28T09:00:00Z");

    @Mock
    private EnrollmentServicePathRepository pathRepository;

    private ServicePathService service;

    @BeforeEach
    void setUp() {
        service = new ServicePathService(pathRepository);
        SignedInUser.signIn(CALLER);
        when(pathRepository.findByEnrollmentIdAndPathCodeAndDeletedFalse(anyInt(), any())).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("enrolling opens one path per distinct code in answers.servicePaths")
    void opensPathsOnEnrolment() {
        service.onEnrolled(ENROLLMENT, Map.of("servicePaths", List.of("COUNSELLING", "MEDIATION", "COUNSELLING")), NOW);

        ArgumentCaptor<EnrollmentServicePath> saved = ArgumentCaptor.forClass(EnrollmentServicePath.class);
        verify(pathRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(EnrollmentServicePath::getPathCode).containsExactly(ServicePath.COUNSELLING, ServicePath.MEDIATION);
        assertThat(saved.getValue().getAddedAt()).isEqualTo(NOW);
        assertThat(saved.getValue().getAddedBy()).isEqualTo(CALLER);
    }

    @Test
    @DisplayName("enrolling without servicePaths opens nothing")
    void noPathsWithoutAnswer() {
        service.onEnrolled(ENROLLMENT, Map.of(), NOW);

        verify(pathRepository, never()).save(any());
    }

    @Test
    @DisplayName("an unknown path code in the enrolment answers is a 422 on answers.servicePaths")
    void unknownEnrolmentPath() {
        assertThatThrownBy(() -> service.onEnrolled(ENROLLMENT, Map.of("servicePaths", List.of("SHELTER")), NOW))
                .isInstanceOfSatisfying(ValidationException.class,
                        error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("answers.servicePaths"));
    }

    @Test
    @DisplayName("ADD_PATH opens a new path")
    void addsPath() {
        service.addServicePath(ENROLLMENT, "LEGAL", NOW);

        ArgumentCaptor<EnrollmentServicePath> saved = ArgumentCaptor.forClass(EnrollmentServicePath.class);
        verify(pathRepository).save(saved.capture());
        assertThat(saved.getValue().getPathCode()).isEqualTo(ServicePath.LEGAL);
        assertThat(saved.getValue().isOpen()).isTrue();
    }

    @Test
    @DisplayName("ADD_PATH re-opens a closed path, clearing its close")
    void reopensClosedPath() {
        EnrollmentServicePath closed = path(ServicePath.MEDIATION);
        closed.setClosedAt(NOW.minusSeconds(3600));
        closed.setCloseOutcomeCode("GOALS_MET");
        when(pathRepository.findByEnrollmentIdAndPathCodeAndDeletedFalse(ENROLLMENT, ServicePath.MEDIATION)).thenReturn(Optional.of(closed));

        service.addServicePath(ENROLLMENT, "MEDIATION", NOW);

        assertThat(closed.getClosedAt()).isNull();
        assertThat(closed.getCloseOutcomeCode()).isNull();
        assertThat(closed.getAddedAt()).isEqualTo(NOW);
        verify(pathRepository).save(closed);
    }

    @Test
    @DisplayName("ADD_PATH on an open path is a 422 PATH_ALREADY_ACTIVE")
    void openPathAlreadyActive() {
        when(pathRepository.findByEnrollmentIdAndPathCodeAndDeletedFalse(ENROLLMENT, ServicePath.LEGAL)).thenReturn(Optional.of(path(ServicePath.LEGAL)));

        assertThatThrownBy(() -> service.addServicePath(ENROLLMENT, "LEGAL", NOW))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.PATH_ALREADY_ACTIVE));
    }

    @Test
    @DisplayName("ADD_PATH with an unknown path is a 422 on pathCode")
    void unknownPath() {
        assertThatThrownBy(() -> service.addServicePath(ENROLLMENT, "legal", NOW))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrors().getFirst().field()).isEqualTo("pathCode"));
    }

    @Test
    @DisplayName("closing SUPPORT_PLAN closes every open path with the outcome; other stages close none")
    void closesPathsOnSupportPlan() {
        EnrollmentServicePath counselling = path(ServicePath.COUNSELLING);
        EnrollmentServicePath legal = path(ServicePath.LEGAL);
        when(pathRepository.findByEnrollmentIdAndClosedAtIsNullAndDeletedFalseOrderByIdAsc(ENROLLMENT)).thenReturn(List.of(counselling, legal));

        service.onStageClosed(ENROLLMENT, "RISK_ASSESSMENT", "GOALS_MET", NOW);
        verify(pathRepository, never()).save(any());

        service.onStageClosed(ENROLLMENT, "SUPPORT_PLAN", "GOALS_MET", NOW);
        assertThat(List.of(counselling, legal)).allSatisfy(path -> {
            assertThat(path.getClosedAt()).isEqualTo(NOW);
            assertThat(path.getCloseOutcomeCode()).isEqualTo("GOALS_MET");
        });
    }

    @Test
    @DisplayName("the open paths are read as their codes")
    void readsOpenPaths() {
        when(pathRepository.findByEnrollmentIdAndClosedAtIsNullAndDeletedFalseOrderByIdAsc(ENROLLMENT))
                .thenReturn(List.of(path(ServicePath.COUNSELLING), path(ServicePath.LEGAL)));

        assertThat(service.findOpenServicePaths(ENROLLMENT)).containsExactly("COUNSELLING", "LEGAL");
    }

    @Test
    @DisplayName("a path form needs its path open: closed or missing is a 422 PATH_NOT_ACTIVE")
    void requiresOpenPath() {
        EnrollmentServicePath closed = path(ServicePath.MEDIATION);
        closed.setClosedAt(NOW);
        when(pathRepository.findByEnrollmentIdAndPathCodeAndDeletedFalse(ENROLLMENT, ServicePath.MEDIATION)).thenReturn(Optional.of(closed));
        when(pathRepository.findByEnrollmentIdAndPathCodeAndDeletedFalse(ENROLLMENT, ServicePath.COUNSELLING))
                .thenReturn(Optional.of(path(ServicePath.COUNSELLING)));

        service.requireOpenPath(ENROLLMENT, ServicePath.COUNSELLING);
        assertThatThrownBy(() -> service.requireOpenPath(ENROLLMENT, ServicePath.MEDIATION))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.PATH_NOT_ACTIVE));
        assertThatThrownBy(() -> service.requireOpenPath(ENROLLMENT, ServicePath.LEGAL))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.PATH_NOT_ACTIVE));
    }

    private static EnrollmentServicePath path(final ServicePath code) {
        EnrollmentServicePath path = new EnrollmentServicePath();
        path.setEnrollmentId(ENROLLMENT);
        path.setPathCode(code);
        path.setAddedAt(NOW.minusSeconds(86400));
        return path;
    }
}
