package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.pillars.wee.dto.TrainingAttendanceRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingPlacementRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingAttendanceResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingAttendanceResultDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentResultDto;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingAttendanceMapper;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingEnrollmentMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingAttendance;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.pillars.wee.repository.TrainingAttendanceRepository;
import com.egroup.creawmerl.pillars.wee.repository.TrainingEnrollmentRepository;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Locale;
import java.time.Duration;
import java.time.Instant;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Field-app writes for the two SKILLING_* forms, kept inside the WEE training boundary. */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrainingFieldRecordService {

    static final String FINANCIAL_LITERACY_STAGE = "FINANCIAL_LITERACY";

    private final TrainingEnrollmentRepository enrollmentRepository;
    private final TrainingAttendanceRepository attendanceRepository;
    private final WeeEnrollmentAccess access;
    private final PartnerInstitutionService institutionService;
    private final StageEngine stageEngine;
    private final TrainingEnrollmentMapper enrollmentMapper;
    private final TrainingAttendanceMapper attendanceMapper;
    private final Clock clock;

    /** Stores a replay-safe field placement and advances the WEE enrolment to FINANCIAL_LITERACY. */
    @Auditable(payloadIndex = 2)
    @Transactional
    public TrainingEnrollmentResultDto recordPlacement(final int participantId, final String pillarCode,
                                                       final TrainingPlacementRequestDto dto) {
        int enrollmentId = access.requireParticipantWEEEnrollment(participantId, pillarCode).id();
        requireDeviceTime(dto.getOccurredAt());
        Optional<TrainingEnrollment> replay = enrollmentRepository.findByClientId(dto.getClientId().toString());
        if (replay.isPresent()) {
            log.debug("[WEE][Training] replayed field placement, returning the earlier one: placementId={}", replay.get().getId());
            TrainingEnrollment earlier = replay.get();
            requireSameEnrollment(earlier.getEnrollmentId(), enrollmentId);
            return new TrainingEnrollmentResultDto(toPlacementDto(earlier), false);
        }
        if (enrollmentRepository.existsByEnrollmentIdAndDeletedFalseAndStatus(enrollmentId, "ACTIVE")) {
            throw ValidationException.duplicate("enrollmentId", "This WEE enrolment already has a live training placement.");
        }

        var answers = dto.getAnswers();
        String institution = trimToNull(answers.getInstitution());
        TrainingEnrollment placement = new TrainingEnrollment();
        placement.setEnrollmentId(enrollmentId);
        placement.setClientId(dto.getClientId().toString());
        placement.setPathway(TrainingEnrollmentMapper.normalizePathway(answers.getPathway()));
        placement.setCourseName(trimToNull(answers.getCourse()));
        placement.setStartDate(dto.getOccurredAt().atZone(ZoneOffset.UTC).toLocalDate());
        placement.setTrainingStatus("ongoing");
        if (institution != null) {
            Integer institutionId = institutionService.findActiveIdByName(institution).orElse(null);
            placement.setPartnerInstitutionId(institutionId);
            if (institutionId == null) placement.setInstitutionName(institution);
        }
        enrollmentRepository.saveAndFlush(placement);
        log.info("[WEE][Training] placement recorded from the field app: placementId={}, enrollmentId={}, partnerInstitutionId={}", placement.getId(), enrollmentId, placement.getPartnerInstitutionId());
        stageEngine.advanceTo(enrollmentId, FINANCIAL_LITERACY_STAGE, SourceChannel.MOBILE, dto.getOccurredAt());
        return new TrainingEnrollmentResultDto(toPlacementDto(placement), true);
    }

    /** Stores replay-safe weekly attendance for the latest live placement on the WEE enrolment. */
    @Auditable(payloadIndex = 2)
    @Transactional
    public TrainingAttendanceResultDto recordAttendance(final int participantId, final String pillarCode,
                                                        final TrainingAttendanceRequestDto dto) {
        int enrollmentId = access.requireParticipantWEEEnrollment(participantId, pillarCode).id();
        requireDeviceTime(dto.getOccurredAt());
        Optional<TrainingAttendance> replay = attendanceRepository.findByClientId(dto.getClientId().toString());
        if (replay.isPresent()) {
            log.debug("[WEE][Training] replayed field attendance, returning the earlier one: attendanceId={}", replay.get().getId());
            TrainingAttendance earlier = replay.get();
            TrainingEnrollment earlierPlacement = enrollmentRepository.findByIdAndDeletedFalse(earlier.getTrainingEnrollmentId())
                    .orElseThrow(() -> ValidationException.duplicate("clientId", "This clientId was already used for another record."));
            requireSameEnrollment(earlierPlacement.getEnrollmentId(), enrollmentId);
            return new TrainingAttendanceResultDto(attendanceMapper.toDto(earlier), false);
        }

        TrainingEnrollment placement = enrollmentRepository.findByEnrollmentIdAndDeletedFalseOrderByIdDesc(enrollmentId).stream()
                .filter(TrainingEnrollment::isActive)
                .findFirst()
                .orElseThrow(() -> new ValidationException(ErrorCode.NO_PLACEMENT, "A live training placement is required.", List.of()));
        var answers = dto.getAnswers();
        int weekNo = TrainingRules.requireWeekNumber(answers.getWeek());
        if (attendanceRepository.findByTrainingEnrollmentIdAndWeekNo(placement.getId(), weekNo).isPresent()) {
            throw ValidationException.duplicate("week", "Attendance for this week is already recorded.");
        }

        TrainingAttendance attendance = new TrainingAttendance();
        attendance.setTrainingEnrollmentId(placement.getId());
        attendance.setClientId(dto.getClientId().toString());
        attendance.setWeekLabel(answers.getWeek().trim());
        attendance.setWeekNo(weekNo);
        attendance.setRecordedOn(dto.getOccurredAt().atZone(ZoneOffset.UTC).toLocalDate());
        attendance.setDaysAttended(answers.getDaysAttended().trim().toUpperCase(Locale.ROOT));
        String practicalAssessment = trimToNull(answers.getPracticalAssessment());
        attendance.setPracticalAssessment(practicalAssessment == null ? null : practicalAssessment.toUpperCase(Locale.ROOT));
        attendance.setTrainerNotes(trimToNull(answers.getTrainerNotes()));
        attendanceRepository.saveAndFlush(attendance);
        log.info("[WEE][Training] attendance recorded: attendanceId={}, placementId={}, weekNo={}", attendance.getId(), placement.getId(), weekNo);
        stageEngine.recordActivity(enrollmentId, dto.getOccurredAt());
        return new TrainingAttendanceResultDto(attendanceMapper.toDto(attendance), true);
    }

    private TrainingEnrollmentResponseDto toPlacementDto(final TrainingEnrollment placement) {
        String institutionName = placement.getInstitutionName();
        Integer institutionId = placement.getPartnerInstitutionId();
        if (institutionName == null && institutionId != null) {
            Map<Integer, String> names = institutionService.findNames(List.of(institutionId));
            institutionName = names.get(institutionId);
        }
        return enrollmentMapper.toDto(placement, institutionName);
    }

    private static void requireSameEnrollment(final int earlierEnrollmentId, final int enrollmentId) {
        if (earlierEnrollmentId != enrollmentId) {
            throw ValidationException.duplicate("clientId", "This clientId was already used for another record.");
        }
    }

    private void requireDeviceTime(final Instant occurredAt) {
        if (occurredAt.isAfter(clock.instant().plus(Duration.ofMinutes(5)))) {
            throw ValidationException.field("occurredAt", "Device time can't be more than five minutes in the future.");
        }
    }
}
