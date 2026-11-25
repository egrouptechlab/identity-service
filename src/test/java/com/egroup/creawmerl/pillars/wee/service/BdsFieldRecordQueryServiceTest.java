package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.BdsMapper;
import com.egroup.creawmerl.pillars.wee.mapper.BdsVisitFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.mapper.GraduationFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.model.GraduationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeBdsVisit;
import com.egroup.creawmerl.pillars.wee.model.WeeGraduation;
import com.egroup.creawmerl.pillars.wee.repository.WeeBdsVisitRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGraduationRepository;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("BdsFieldRecordQueryService: BDS visit and graduation history for the app")
class BdsFieldRecordQueryServiceTest {

    @Mock private WeeEnrollmentAccess access;
    @Mock private WeeBdsVisitRepository visitRepository;
    @Mock private WeeGraduationRepository graduationRepository;
    @Mock private DocumentQueryService documentQueryService;
    @Mock private AuditLogService auditLogService;
    @Spy private BdsMapper bdsMapper;
    @Spy private BdsVisitFieldRecordMapper visitRecordMapper;
    @Spy private GraduationFieldRecordMapper graduationRecordMapper;
    @InjectMocks private BdsFieldRecordQueryService service;

    @BeforeEach
    void enrolment() {
        when(access.requireParticipantWEEEnrollment(12, "WEE")).thenReturn(new LiveEnrollmentDto(40, 12, 2, 5, null));
    }

    @Test
    @DisplayName("visits with their number and author, and no occurredAt")
    void listVisits() {
        WeeBdsVisit visit = new WeeBdsVisit();
        visit.setId(61);
        visit.setVisitNo(2);
        visit.setClientId("c-61");
        when(visitRepository.findByEnrollmentIdAndDeletedFalse(40, PageRequest.of(0, 20, Sort.by("id")))).thenReturn(new PageImpl<>(List.of(visit)));
        when(auditLogService.findCreationLogs(WeeBdsVisit.TABLE, List.of(61))).thenReturn(Map.of(61, TrainingFieldRecordQueryServiceTest.creationLog()));

        WeeFieldRecordResponseDto record = service.listVisits(12, "WEE", new PagedFiltersDto()).items().getFirst();

        assertThat(record.getFormCode()).isEqualTo(BdsMapper.VISIT_FORM);
        assertThat(record.getAnswers()).containsEntry("visitNo", 2);
        assertThat(record.getRecordedBy().name()).isEqualTo("Cynthia Chelimo");
        assertThat(record.getOccurredAt()).isNull();
    }

    @Test
    @DisplayName("a graduated enrolment has one graduation record with its documents")
    void listsGraduatedForm() {
        WeeGraduation graduation = graduation(GraduationStatus.GRADUATED);
        when(graduationRepository.findByEnrollmentId(40)).thenReturn(Optional.of(graduation));
        when(documentQueryService.listDocuments(new DocumentOwnerDto(DocumentOwnerType.GRADUATION, 70, 12), null)).thenReturn(List.of());
        when(auditLogService.findCreationLogs(WeeGraduation.TABLE, List.of(70))).thenReturn(Map.of());

        PaginatedResponseDto<WeeFieldRecordResponseDto> page = service.listGraduations(12, "WEE", new PagedFiltersDto());

        assertThat(page.totalItems()).isEqualTo(1);
        assertThat(page.items().getFirst().getFormCode()).isEqualTo(BdsMapper.GRADUATION_FORM);
        assertThat(page.items().getFirst().getAnswers()).containsEntry("graduationDate", LocalDate.parse("2026-10-30"));
    }

    @ParameterizedTest
    @EnumSource(value = GraduationStatus.class, names = "GRADUATED", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("a graduation not yet filled in isn't a record")
    void skipsGraduationBeforeTheForm(final GraduationStatus status) {
        when(graduationRepository.findByEnrollmentId(40)).thenReturn(Optional.of(graduation(status)));

        assertThat(service.listGraduations(12, "WEE", new PagedFiltersDto()).items()).isEmpty();
        verifyNoInteractions(documentQueryService);
    }

    private static WeeGraduation graduation(final GraduationStatus status) {
        WeeGraduation graduation = new WeeGraduation();
        graduation.setId(70);
        graduation.setEnrollmentId(40);
        graduation.setGraduationStatus(status);
        graduation.setGraduationDate(LocalDate.parse("2026-10-30"));
        return graduation;
    }
}
