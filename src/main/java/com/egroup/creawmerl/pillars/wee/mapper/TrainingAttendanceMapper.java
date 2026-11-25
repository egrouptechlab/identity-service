package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.pillars.wee.dto.TrainingAttendanceResponseDto;
import com.egroup.creawmerl.pillars.wee.model.TrainingAttendance;
import org.springframework.stereotype.Component;

/** Maps weekly training attendance rows. */
@Component
public class TrainingAttendanceMapper {

    public TrainingAttendanceResponseDto toDto(final TrainingAttendance attendance) {
        return TrainingAttendanceResponseDto.builder()
                .id(attendance.getId())
                .createdAt(attendance.getCreatedAt())
                .clientId(attendance.getClientId())
                .weekLabel(attendance.getWeekLabel())
                .weekNo(attendance.getWeekNo())
                .recordedOn(attendance.getRecordedOn())
                .daysAttended(attendance.getDaysAttended())
                .practicalAssessment(attendance.getPracticalAssessment())
                .trainerNotes(attendance.getTrainerNotes())
                .build();
    }
}
