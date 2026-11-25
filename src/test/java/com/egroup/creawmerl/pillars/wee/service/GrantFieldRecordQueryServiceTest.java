package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationMapper;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("GrantFieldRecordQueryService: grant application history for the app")
class GrantFieldRecordQueryServiceTest {

    @Mock private WeeEnrollmentAccess access;
    @Mock private WeeGrantApplicationRepository applicationRepository;
    @Mock private DocumentQueryService documentQueryService;
    @Mock private AuditLogService auditLogService;
    @Spy private GrantApplicationMapper applicationMapper;
    @Spy private GrantApplicationFieldRecordMapper recordMapper;
    @InjectMocks private GrantFieldRecordQueryService service;

    @Test
    @DisplayName("applications with their documents and author, both loaded once per page, and no occurredAt")
    void listApplications() {
        when(access.requireParticipantWEEEnrollment(12, "WEE")).thenReturn(new LiveEnrollmentDto(40, 12, 2, 5, null));
        WeeGrantApplication application = new WeeGrantApplication();
        application.setId(33);
        application.setParticipantId(12);
        application.setClientId("c-33");
        application.setProjectId(9);
        application.setRequestedAmount(new BigDecimal("50000.00"));
        when(applicationRepository.findByEnrollmentIdAndDeletedFalse(40, PageRequest.of(0, 20, Sort.by("id"))))
                .thenReturn(new PageImpl<>(List.of(application)));
        DocumentResponseDto plan = mock(DocumentResponseDto.class);
        when(documentQueryService.listDocumentsByOwner(DocumentOwnerType.GRANT_APPLICATION, List.of(33))).thenReturn(Map.of(33, List.of(plan)));
        when(auditLogService.findCreationLogs(WeeGrantApplication.TABLE, List.of(33)))
                .thenReturn(Map.of(33, TrainingFieldRecordQueryServiceTest.creationLog()));

        WeeFieldRecordResponseDto record = service.listApplications(12, "WEE", new PagedFiltersDto()).items().getFirst();

        assertThat(record.getFormCode()).isEqualTo(GrantApplicationMapper.APPLICATION_FORM);
        assertThat(record.getClientId()).isEqualTo("c-33");
        assertThat(record.getAnswers()).containsEntry("projectId", 9).containsEntry("requestedAmount", new BigDecimal("50000.00"));
        assertThat(record.getDocuments()).containsExactly(plan);
        assertThat(record.getRecordedBy()).isEqualTo(new RecordedByDto(7, "Cynthia Chelimo"));
        assertThat(record.getOccurredAt()).isNull();
    }
}
