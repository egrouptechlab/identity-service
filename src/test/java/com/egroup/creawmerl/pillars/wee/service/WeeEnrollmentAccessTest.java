package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WEE training enrolment ownership")
class WeeEnrollmentAccessTest {

    @Mock
    private LiveEnrollmentService enrollmentService;
    @Mock
    private PillarService pillarService;

    @Test
    void allowsLiveWEEEnrolmentsOnly() {
        when(pillarService.findActivePillarId("WEE")).thenReturn(Optional.of(2));
        LiveEnrollmentDto weeEnrollment = new LiveEnrollmentDto(24, 12, 2, 53, "Intake");
        when(enrollmentService.findLiveEnrollment(24)).thenReturn(Optional.of(weeEnrollment));
        when(enrollmentService.findLiveEnrollment(25))
                .thenReturn(Optional.of(new LiveEnrollmentDto(25, 12, 3, 60, "Intake")));

        assertThat(new WeeEnrollmentAccess(enrollmentService, pillarService).requireLiveEnrollment(24)).isEqualTo(weeEnrollment);
        assertThatThrownBy(() -> new WeeEnrollmentAccess(enrollmentService, pillarService).requireLiveEnrollment(25))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void resolvesTheParticipantsLiveWEEEnrolmentFromTheFieldRoute() {
        when(pillarService.findActivePillarId("WEE")).thenReturn(Optional.of(2));
        LiveEnrollmentDto weeEnrollment = new LiveEnrollmentDto(24, 12, 2, 53, "Intake");
        when(enrollmentService.findLiveEnrollment(12, 2)).thenReturn(Optional.of(weeEnrollment));

        assertThat(new WeeEnrollmentAccess(enrollmentService, pillarService)
                .requireParticipantWEEEnrollment(12, "WEE")).isEqualTo(weeEnrollment);
    }

    @Test
    void hidesNonWEEFieldRoutesAsNotFound() {
        when(pillarService.findActivePillarId("VAWG")).thenReturn(Optional.of(1));
        when(pillarService.findActivePillarId("WEE")).thenReturn(Optional.of(2));

        assertThatThrownBy(() -> new WeeEnrollmentAccess(enrollmentService, pillarService)
                .requireParticipantWEEEnrollment(12, "VAWG"))
                .isInstanceOf(NotFoundException.class);
    }
}
