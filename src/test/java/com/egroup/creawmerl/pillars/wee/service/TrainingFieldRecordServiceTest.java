package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.pillars.wee.dto.TrainingAttendanceAnswersDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingAttendanceRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingPlacementAnswersDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingPlacementRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingAttendanceResultDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentResultDto;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingAttendanceMapper;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingEnrollmentMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingAttendance;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.pillars.wee.repository.TrainingAttendanceRepository;
import com.egroup.creawmerl.pillars.wee.repository.TrainingEnrollmentRepository;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WEE training field records")
class TrainingFieldRecordServiceTest {

    private static final int ENROLLMENT_ID = 24;
    private static final int PLACEMENT_ID = 51;
    private static final Instant OCCURRED_AT = Instant.parse("2026-10-04T13:40:00Z");
    private static final int PARTICIPANT_ID = 12;
    private static final String PILLAR_CODE = "WEE";
    private static final UUID PLACEMENT_CLIENT_ID = UUID.fromString("c3f0a1b2-3c4d-4e5f-8a9b-0c1d2e3f4a5b");
    private static final UUID ATTENDANCE_CLIENT_ID = UUID.fromString("d4f1a2b3-4d5e-4f60-9a0b-1c2d3e4f5a6b");

    @Mock
    private TrainingEnrollmentRepository enrollmentRepository;
    @Mock
    private TrainingAttendanceRepository attendanceRepository;
    @Mock
    private WeeEnrollmentAccess access;
    @Mock
    private PartnerInstitutionService institutionService;
    @Mock
    private StageEngine stageEngine;

    private TrainingFieldRecordService service;

    @BeforeEach
    void setUp() {
        service = new TrainingFieldRecordService(enrollmentRepository, attendanceRepository, access, institutionService,
                stageEngine, new TrainingEnrollmentMapper(), new TrainingAttendanceMapper(),
                Clock.fixed(Instant.parse("2026-10-04T14:00:00Z"), java.time.ZoneOffset.UTC));
        when(access.requireParticipantWEEEnrollment(PARTICIPANT_ID, PILLAR_CODE))
                .thenReturn(new LiveEnrollmentDto(ENROLLMENT_ID, 12, 2, 53, "Intake"));
    }

    @Test
    @DisplayName("a placement uses WEE, records institution fallback, and advances to FINANCIAL_LITERACY")
    void recordsPlacement() {
        when(enrollmentRepository.findByClientId(PLACEMENT_CLIENT_ID.toString())).thenReturn(Optional.empty());
        when(enrollmentRepository.existsByEnrollmentIdAndDeletedFalseAndStatus(ENROLLMENT_ID, "ACTIVE")).thenReturn(false);
        when(institutionService.findActiveIdByName("Community Centre")).thenReturn(Optional.empty());
        when(enrollmentRepository.saveAndFlush(any(TrainingEnrollment.class))).thenAnswer(call -> {
            TrainingEnrollment placement = call.getArgument(0);
            placement.setId(PLACEMENT_ID);
            return placement;
        });

        TrainingEnrollmentResultDto result = service.recordPlacement(PARTICIPANT_ID, PILLAR_CODE,
                placementRequest(
                        PLACEMENT_CLIENT_ID, "LIFE_SKILLS", " Community Centre ", " Budgeting ", OCCURRED_AT));

        assertThat(result.created()).isTrue();
        assertThat(result.placement().getPathway()).isEqualTo("life_skills");
        assertThat(result.placement().getInstitutionName()).isEqualTo("Community Centre");
        assertThat(result.placement().getCourseName()).isEqualTo("Budgeting");
        assertThat(result.placement().getTrainingStatus()).isEqualTo("ongoing");
        assertThat(result.placement().getStartDate().toString()).isEqualTo("2026-10-04");
        verify(stageEngine).advanceTo(ENROLLMENT_ID, "FINANCIAL_LITERACY", SourceChannel.MOBILE, OCCURRED_AT);
    }

    @Test
    @DisplayName("a replayed placement returns the original row and does not advance the stage again")
    void replaysPlacement() {
        TrainingEnrollment earlier = new TrainingEnrollment();
        earlier.setId(PLACEMENT_ID);
        earlier.setEnrollmentId(ENROLLMENT_ID);
        earlier.setPathway("tvet");
        earlier.setTrainingStatus("ongoing");
        when(enrollmentRepository.findByClientId(PLACEMENT_CLIENT_ID.toString())).thenReturn(Optional.of(earlier));

        TrainingEnrollmentResultDto result = service.recordPlacement(PARTICIPANT_ID, PILLAR_CODE,
                placementRequest(PLACEMENT_CLIENT_ID, "TVET", null, "Course", OCCURRED_AT));

        assertThat(result.created()).isFalse();
        assertThat(result.placement().getId()).isEqualTo(PLACEMENT_ID);
        verify(enrollmentRepository, never()).saveAndFlush(any());
        verify(stageEngine, never()).advanceTo(any(Integer.class), any(String.class), any(), any());
    }

    @Test
    @DisplayName("attendance requires a live placement and stores the week number")
    void recordsAttendance() {
        TrainingEnrollment placement = new TrainingEnrollment();
        placement.setId(PLACEMENT_ID);
        placement.setEnrollmentId(ENROLLMENT_ID);
        when(enrollmentRepository.findByEnrollmentIdAndDeletedFalseOrderByIdDesc(ENROLLMENT_ID))
                .thenReturn(java.util.List.of(placement));
        when(attendanceRepository.findByClientId(ATTENDANCE_CLIENT_ID.toString())).thenReturn(Optional.empty());
        when(attendanceRepository.findByTrainingEnrollmentIdAndWeekNo(PLACEMENT_ID, 7)).thenReturn(Optional.empty());
        when(attendanceRepository.saveAndFlush(any(TrainingAttendance.class))).thenAnswer(call -> {
            TrainingAttendance attendance = call.getArgument(0);
            attendance.setId(81);
            return attendance;
        });

        var request = attendanceRequest();
        request.getAnswers().setPracticalAssessment("COMPETENT");
        request.getAnswers().setTrainerNotes("Good progress");
        TrainingAttendanceResultDto result = service.recordAttendance(PARTICIPANT_ID, PILLAR_CODE, request);

        assertThat(result.created()).isTrue();
        assertThat(result.attendance().getWeekNo()).isEqualTo(7);
        assertThat(result.attendance().getDaysAttended()).isEqualTo("DAYS_3_4");
        verify(stageEngine).recordActivity(ENROLLMENT_ID, OCCURRED_AT);
    }

    @Test
    @DisplayName("attendance without a placement returns NO_PLACEMENT")
    void requiresPlacement() {
        when(attendanceRepository.findByClientId(ATTENDANCE_CLIENT_ID.toString())).thenReturn(Optional.empty());
        when(enrollmentRepository.findByEnrollmentIdAndDeletedFalseOrderByIdDesc(ENROLLMENT_ID)).thenReturn(java.util.List.of());

        assertThatThrownBy(() -> service.recordAttendance(PARTICIPANT_ID, PILLAR_CODE,
                attendanceRequest()))
                .isInstanceOfSatisfying(ValidationException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.NO_PLACEMENT));
    }

    @Test
    @DisplayName("attendance cannot be duplicated for a placement and week")
    void rejectsDuplicateWeek() {
        TrainingEnrollment placement = new TrainingEnrollment();
        placement.setId(PLACEMENT_ID);
        placement.setEnrollmentId(ENROLLMENT_ID);
        TrainingAttendance earlier = new TrainingAttendance();
        earlier.setId(80);
        when(attendanceRepository.findByClientId(ATTENDANCE_CLIENT_ID.toString())).thenReturn(Optional.empty());
        when(enrollmentRepository.findByEnrollmentIdAndDeletedFalseOrderByIdDesc(ENROLLMENT_ID))
                .thenReturn(java.util.List.of(placement));
        when(attendanceRepository.findByTrainingEnrollmentIdAndWeekNo(PLACEMENT_ID, 7)).thenReturn(Optional.of(earlier));

        assertThatThrownBy(() -> service.recordAttendance(PARTICIPANT_ID, PILLAR_CODE,
                attendanceRequest()))
                .isInstanceOf(ValidationException.class);
        verify(attendanceRepository, never()).saveAndFlush(any());
        verify(stageEngine, never()).recordActivity(ENROLLMENT_ID, OCCURRED_AT);
    }

    @Test
    @DisplayName("a replayed attendance clientId returns the same weekly record")
    void replaysAttendance() {
        TrainingAttendance earlier = new TrainingAttendance();
        earlier.setId(81);
        earlier.setTrainingEnrollmentId(PLACEMENT_ID);
        earlier.setWeekNo(7);
        earlier.setWeekLabel("Week 7");
        TrainingEnrollment placement = new TrainingEnrollment();
        placement.setId(PLACEMENT_ID);
        placement.setEnrollmentId(ENROLLMENT_ID);
        when(attendanceRepository.findByClientId(ATTENDANCE_CLIENT_ID.toString())).thenReturn(Optional.of(earlier));
        when(enrollmentRepository.findByIdAndDeletedFalse(PLACEMENT_ID)).thenReturn(Optional.of(placement));

        TrainingAttendanceResultDto result = service.recordAttendance(PARTICIPANT_ID, PILLAR_CODE,
                attendanceRequest());

        assertThat(result.created()).isFalse();
        assertThat(result.attendance().getId()).isEqualTo(81);
        verify(attendanceRepository, never()).saveAndFlush(any());
        verify(stageEngine, never()).recordActivity(ENROLLMENT_ID, OCCURRED_AT);
    }

    @Test
    @DisplayName("device timestamps beyond the five-minute allowance are rejected")
    void rejectsFutureDeviceTime() {
        Instant future = Instant.parse("2026-10-04T14:05:01Z");
        assertThatThrownBy(() -> service.recordPlacement(PARTICIPANT_ID, PILLAR_CODE,
                placementRequest(PLACEMENT_CLIENT_ID, "TVET", null, "Course", future)))
                .isInstanceOf(ValidationException.class);
        verify(enrollmentRepository, never()).findByClientId(PLACEMENT_CLIENT_ID.toString());
    }

    private static TrainingPlacementRequestDto placementRequest(
            final UUID clientId, final String pathway, final String institution,
            final String course, final Instant occurredAt) {
        var answers = new TrainingPlacementAnswersDto();
        answers.setPathway(pathway);
        answers.setInstitution(institution);
        answers.setCourse(course);
        var request = new TrainingPlacementRequestDto();
        request.setClientId(clientId);
        request.setAnswers(answers);
        request.setOccurredAt(occurredAt);
        return request;
    }

    private static TrainingAttendanceRequestDto attendanceRequest() {
        var answers = new TrainingAttendanceAnswersDto();
        answers.setWeek("Week 7");
        answers.setDaysAttended("DAYS_3_4");
        var request = new TrainingAttendanceRequestDto();
        request.setClientId(ATTENDANCE_CLIENT_ID);
        request.setAnswers(answers);
        request.setOccurredAt(OCCURRED_AT);
        return request;
    }
}
