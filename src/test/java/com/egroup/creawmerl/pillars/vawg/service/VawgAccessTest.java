package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("VawgAccess: a participant's VAWG enrolment for the field routes")
class VawgAccessTest {

    @Mock private PillarService pillarService;
    @Mock private LiveEnrollmentService liveEnrollments;
    @InjectMocks private VawgAccess access;

    @BeforeEach
    void pillars() {
        when(pillarService.findActivePillarId("VAWG")).thenReturn(Optional.of(1));
        when(pillarService.findActivePillarId("1")).thenReturn(Optional.of(1));
        when(pillarService.findActivePillarId("WEE")).thenReturn(Optional.of(2));
    }

    @Test
    @DisplayName("finds the live enrolment by pillar code or id")
    void findsEnrolment() {
        LiveEnrollmentDto enrollment = new LiveEnrollmentDto(40, 12, 1, 3, null);
        when(liveEnrollments.findLiveEnrollment(12, 1)).thenReturn(Optional.of(enrollment));

        assertThat(access.requireParticipantEnrollment(12, "VAWG")).isEqualTo(enrollment);
        assertThat(access.requireParticipantEnrollment(12, "1")).isEqualTo(enrollment);
    }

    @Test
    @DisplayName("404 for another pillar or without a live VAWG enrolment")
    void notFound() {
        when(liveEnrollments.findLiveEnrollment(12, 1)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> access.requireParticipantEnrollment(12, "WEE")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> access.requireParticipantEnrollment(12, "VAWG")).isInstanceOf(NotFoundException.class);
    }
}
