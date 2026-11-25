package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.WeeGrantApplicationCaptureResultDto;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

/** Maps a captured grant application and its audit attribution to the field API response. */
@Component
public class GrantApplicationFieldRecordMapper {

    public WeeFieldRecordResponseDto toRecord(final WeeGrantApplicationCaptureResultDto application,
                                              final Instant occurredAt, final AuditLogResponseDto creationLog) {
        return WeeFieldRecordResponseDto.builder()
                .id(application.getId())
                .formCode(application.getFormCode())
                .clientId(application.getClientId())
                .answers(Collections.unmodifiableMap(application.getAnswers()))
                .documents(List.<Object>copyOf(application.getDocuments()))
                .createdAt(application.getCreatedAt())
                .occurredAt(occurredAt)
                .recordedBy(RecordedByDto.from(creationLog))
                .build();
    }
}
