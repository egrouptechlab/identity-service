package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.WeeFieldRecordResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingAttendanceMapper;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingEnrollmentMapper;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingFieldRecordMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingAttendance;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.pillars.wee.repository.TrainingAttendanceRepository;
import com.egroup.creawmerl.pillars.wee.repository.TrainingEnrollmentRepository;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import org.junit.jupiter.api.BeforeEach;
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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TrainingFieldRecordQueryService: placement and attendance history for the app")
class TrainingFieldRecordQueryServiceTest {

    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 20, Sort.by("id"));

    @Mock private WeeEnrollmentAccess access;
    @Mock private TrainingEnrollmentRepository placementRepository;
    @Mock private TrainingAttendanceRepository attendanceRepository;
    @Mock private PartnerInstitutionService institutionService;
    @Mock private AuditLogService auditLogService;
    @Spy private TrainingEnrollmentMapper placementMapper;
    @Spy private TrainingAttendanceMapper attendanceMapper;
    @Spy private TrainingFieldRecordMapper recordMapper;
    @InjectMocks private TrainingFieldRecordQueryService service;

    @BeforeEach
    void enrolment() {
        when(access.requireParticipantWEEEnrollment(12, "WEE")).thenReturn(new LiveEnrollmentDto(40, 12, 2, 5, null));
    }

    @Test
    @DisplayName("placements show the linked institution's name, their author, and no occurredAt")
    void listPlacements() {
        TrainingEnrollment linked = placement(51, "c-51", 3, null);
        TrainingEnrollment typed = placement(52, null, null, "Mama Lucy Salon");
        when(placementRepository.findByEnrollmentIdAndDeletedFalse(40, FIRST_PAGE)).thenReturn(new PageImpl<>(List.of(linked, typed)));
        when(institutionService.findNames(List.of(3))).thenReturn(Map.of(3, "Kenya Technical Institute"));
        when(auditLogService.findCreationLogs(TrainingEnrollment.TABLE, List.of(51, 52))).thenReturn(Map.of(51, creationLog()));

        PaginatedResponseDto<WeeFieldRecordResponseDto> page = service.listPlacements(12, "WEE", new PagedFiltersDto());

        assertThat(page.items()).extracting(WeeFieldRecordResponseDto::getId).containsExactly(51, 52);
        WeeFieldRecordResponseDto first = page.items().getFirst();
        assertThat(first.getFormCode()).isEqualTo(TrainingFieldRecordMapper.PLACEMENT_FORM);
        assertThat(first.getClientId()).isEqualTo("c-51");
        assertThat(first.getAnswers()).containsEntry("institution", "Kenya Technical Institute").containsEntry("course", "Tailoring");
        assertThat(first.getRecordedBy()).isEqualTo(new RecordedByDto(7, "Cynthia Chelimo"));
        assertThat(first.getOccurredAt()).isNull();
        assertThat(page.items().get(1).getAnswers()).containsEntry("institution", "Mama Lucy Salon");
        assertThat(page.items().get(1).getRecordedBy()).isNull();
    }

    @Test
    @DisplayName("attendance of the enrolment's placements, with its own clientId")
    void listAttendance() {
        TrainingAttendance attendance = new TrainingAttendance();
        attendance.setId(81);
        attendance.setClientId("c-81");
        attendance.setWeekLabel("Week 7");
        attendance.setDaysAttended("DAYS_5");
        when(attendanceRepository.findByEnrollmentId(40, FIRST_PAGE)).thenReturn(new PageImpl<>(List.of(attendance)));
        when(auditLogService.findCreationLogs(TrainingAttendance.TABLE, List.of(81))).thenReturn(Map.of(81, creationLog()));

        WeeFieldRecordResponseDto record = service.listAttendance(12, "WEE", new PagedFiltersDto()).items().getFirst();

        assertThat(record.getFormCode()).isEqualTo(TrainingFieldRecordMapper.ATTENDANCE_FORM);
        assertThat(record.getClientId()).isEqualTo("c-81");
        assertThat(record.getAnswers()).containsEntry("week", "Week 7").containsEntry("daysAttended", "DAYS_5");
    }

    private static TrainingEnrollment placement(final int id, final String clientId, final Integer institutionId, final String institutionName) {
        TrainingEnrollment placement = new TrainingEnrollment();
        placement.setId(id);
        placement.setEnrollmentId(40);
        placement.setClientId(clientId);
        placement.setPartnerInstitutionId(institutionId);
        placement.setInstitutionName(institutionName);
        placement.setCourseName("Tailoring");
        placement.setPathway("tvet");
        return placement;
    }

    static AuditLogResponseDto creationLog() {
        return AuditLogResponseDto.builder().id(1).action("CREATE").performedBy(7).performedByName("Cynthia Chelimo").build();
    }
}
