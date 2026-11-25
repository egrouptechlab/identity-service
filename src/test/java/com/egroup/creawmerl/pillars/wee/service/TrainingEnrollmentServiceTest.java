package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.service.assignee.AssigneeService;
import com.egroup.creawmerl.pillars.wee.dto.CreateTrainingEnrollmentDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.UpdateTrainingEnrollmentDto;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingEnrollmentMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.pillars.wee.repository.TrainingEnrollmentRepository;
import com.egroup.creawmerl.shared.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WEE training placement management")
class TrainingEnrollmentServiceTest {

    private static final int ENROLLMENT_ID = 24;

    @Mock
    private TrainingEnrollmentRepository enrollmentRepository;
    @Mock
    private WeeEnrollmentAccess access;
    @Mock
    private PartnerInstitutionService institutionService;
    @Mock
    private AssigneeService assigneeService;

    private TrainingEnrollmentService service;

    @BeforeEach
    void setUp() {
        service = new TrainingEnrollmentService(enrollmentRepository, access, institutionService, assigneeService,
                new TrainingEnrollmentMapper());
    }

    @Test
    @DisplayName("a valid placement is created for the WEE enrolment")
    void createsPlacement() {
        when(access.requireWeePillarId()).thenReturn(2);
        when(institutionService.isActive(3)).thenReturn(true);
        when(institutionService.findNames(any())).thenReturn(Map.of());
        when(enrollmentRepository.saveAndFlush(any(TrainingEnrollment.class))).thenAnswer(call -> {
            TrainingEnrollment placement = call.getArgument(0);
            placement.setId(51);
            return placement;
        });

        var request = placementRequest();
        request.setPartnerInstitutionId(3);
        request.setTrainerProfessionalId(8);
        request.setCourseName("Tailoring");
        request.setStartDate(LocalDate.parse("2026-03-01"));
        request.setTrainingStatus("ONGOING");
        TrainingEnrollmentResponseDto response = service.createPlacement(request);

        assertThat(response.getId()).isEqualTo(51);
        assertThat(response.getPathway()).isEqualTo("tvet");
        assertThat(response.getTrainingStatus()).isEqualTo("ongoing");
        verify(access).requireLiveEnrollment(ENROLLMENT_ID);
        verify(assigneeService).requireAssignable("trainerProfessionalId", 2, AssigneeRole.TRAINER, PersonKind.PROFESSIONAL, 8);
    }

    @Test
    @DisplayName("a live placement is unique per WEE enrolment")
    void rejectsDuplicate() {
        when(enrollmentRepository.existsByEnrollmentIdAndDeletedFalseAndStatus(ENROLLMENT_ID, "ACTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.createPlacement(placementRequest()))
                .isInstanceOf(ValidationException.class);
        verify(enrollmentRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("ongoing placements cannot contain completion or employment data")
    void rejectsOngoingEmploymentData() {
        var request = placementRequest();
        request.setStartDate(LocalDate.parse("2026-03-01"));
        request.setCompletionDate(LocalDate.parse("2026-04-01"));
        assertThatThrownBy(() -> service.createPlacement(request))
                .isInstanceOf(ValidationException.class);
        verify(enrollmentRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("completed placements require a completion date on or after the start date")
    void requiresValidCompletionDate() {
        var request = placementRequest();
        request.setStartDate(LocalDate.parse("2026-03-01"));
        request.setCompletionDate(LocalDate.parse("2026-02-28"));
        request.setTrainingStatus("completed");
        assertThatThrownBy(() -> service.createPlacement(request))
                .isInstanceOf(ValidationException.class);
        verify(enrollmentRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a corrected placement is revalidated against its resulting lifecycle")
    void updatesPlacement() {
        TrainingEnrollment placement = new TrainingEnrollment();
        placement.setId(51);
        placement.setEnrollmentId(ENROLLMENT_ID);
        placement.setPathway("tvet");
        placement.setTrainingStatus("ongoing");
        placement.setStartDate(LocalDate.parse("2026-03-01"));
        when(enrollmentRepository.findByIdAndDeletedFalse(51)).thenReturn(Optional.of(placement));
        when(enrollmentRepository.saveAndFlush(placement)).thenReturn(placement);

        var request = new UpdateTrainingEnrollmentDto();
        request.setCompletionDate(LocalDate.parse("2026-04-01"));
        request.setTrainingStatus("completed");
        request.setCurrentWorkStatus("employed");
        request.setWorkstation("Nairobi");
        TrainingEnrollmentResponseDto response = service.updatePlacement(51, request);

        assertThat(response.getTrainingStatus()).isEqualTo("completed");
        assertThat(response.getCurrentWorkStatus()).isEqualTo("employed");
    }

    private static CreateTrainingEnrollmentDto placementRequest() {
        var request = new CreateTrainingEnrollmentDto();
        request.setEnrollmentId(ENROLLMENT_ID);
        request.setPathway("TVET");
        request.setTrainingStatus("ongoing");
        return request;
    }
}
