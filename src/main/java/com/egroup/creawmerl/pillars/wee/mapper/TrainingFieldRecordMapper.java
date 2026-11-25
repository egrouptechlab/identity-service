package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingAttendanceResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentResponseDto;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maps persisted WEE training records to field responses; {@code occurredAt} is known only on capture. */
@Component
public class TrainingFieldRecordMapper {

    public static final String PLACEMENT_FORM = "SKILLING_TRAINING_PLACEMENT";
    public static final String ATTENDANCE_FORM = "SKILLING_ATTENDANCE";

    public WeeFieldRecordResponseDto toPlacementRecord(
            final TrainingEnrollmentResponseDto placement, final String clientId, final Instant occurredAt,
            final AuditLogResponseDto creationLog) {
        Map<String, Object> answers = new LinkedHashMap<>();
        answers.put("pathway", placement.getPathway());
        answers.put("institution", placement.getInstitutionName());
        answers.put("course", placement.getCourseName());
        return toRecord(placement.getId(), PLACEMENT_FORM, clientId, answers, placement.getCreatedAt(), creationLog, occurredAt);
    }

    public WeeFieldRecordResponseDto toAttendanceRecord(
            final TrainingAttendanceResponseDto attendance, final Instant occurredAt, final AuditLogResponseDto creationLog) {
        Map<String, Object> answers = new LinkedHashMap<>();
        answers.put("week", attendance.getWeekLabel());
        answers.put("daysAttended", attendance.getDaysAttended());
        answers.put("practicalAssessment", attendance.getPracticalAssessment());
        answers.put("trainerNotes", attendance.getTrainerNotes());
        return toRecord(attendance.getId(), ATTENDANCE_FORM, attendance.getClientId(), answers, attendance.getCreatedAt(), creationLog, occurredAt);
    }

    private WeeFieldRecordResponseDto toRecord(
            final int id, final String formCode, final String clientId, final Map<String, Object> answers,
            final Instant createdAt, final AuditLogResponseDto creationLog, final Instant occurredAt) {
        return WeeFieldRecordResponseDto.builder()
                .id(id)
                .formCode(formCode)
                .clientId(clientId)
                .answers(Collections.unmodifiableMap(answers))
                .documents(List.of())
                .occurredAt(occurredAt)
                .recordedBy(RecordedByDto.from(creationLog))
                .createdAt(createdAt)
                .build();
    }

}
