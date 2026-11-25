package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.pillars.wee.dto.WeeBdsVisitCaptureResultDto;
import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

/** Maps a captured business-development support visit to the field API response. */
@Component
public class BdsVisitFieldRecordMapper {

    public WeeFieldRecordResponseDto toRecord(final WeeBdsVisitCaptureResultDto visit,
                                              final Instant occurredAt, final AuditLogResponseDto creationLog) {
        return WeeFieldRecordResponseDto.builder()
                .id(visit.getId())
                .formCode(visit.getFormCode())
                .clientId(visit.getClientId())
                .answers(Collections.unmodifiableMap(visit.getAnswers()))
                .documents(List.<Object>copyOf(visit.getDocuments()))
                .createdAt(visit.getCreatedAt())
                .occurredAt(occurredAt)
                .recordedBy(RecordedByDto.from(creationLog))
                .build();
    }
}
