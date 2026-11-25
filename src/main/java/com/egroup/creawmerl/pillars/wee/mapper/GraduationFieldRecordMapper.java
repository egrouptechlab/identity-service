package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.pillars.wee.dto.WeeGraduationCaptureResultDto;
import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

/** Maps a captured graduation's exit outcomes and documents to the field API response. */
@Component
public class GraduationFieldRecordMapper {

    public WeeFieldRecordResponseDto toRecord(final WeeGraduationCaptureResultDto graduation,
                                              final Instant occurredAt, final AuditLogResponseDto creationLog) {
        return WeeFieldRecordResponseDto.builder()
                .id(graduation.getId())
                .formCode(graduation.getFormCode())
                .clientId(graduation.getClientId())
                .answers(Collections.unmodifiableMap(graduation.getAnswers()))
                .documents(List.<Object>copyOf(graduation.getDocuments()))
                .createdAt(graduation.getCreatedAt())
                .occurredAt(occurredAt)
                .recordedBy(RecordedByDto.from(creationLog))
                .build();
    }
}
