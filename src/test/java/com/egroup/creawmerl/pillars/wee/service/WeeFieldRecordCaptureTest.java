package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GraduationRejectionDto;
import com.egroup.creawmerl.pillars.wee.mapper.BdsMapper;
import com.egroup.creawmerl.pillars.wee.model.GraduationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeBdsVisit;
import com.egroup.creawmerl.pillars.wee.model.WeeGraduation;
import com.egroup.creawmerl.pillars.wee.repository.WeeBdsVisitRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGraduationRepository;
import com.egroup.creawmerl.pillars.wee.service.BdsVisitService;
import com.egroup.creawmerl.pillars.wee.service.GraduationApprovalService;
import com.egroup.creawmerl.pillars.wee.service.GraduationFieldService;
import com.egroup.creawmerl.pillars.wee.service.GraduationQueryService;
import com.egroup.creawmerl.pillars.wee.dto.BdsVisitRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.BdsVisitAnswersDto;
import com.egroup.creawmerl.pillars.wee.dto.GraduationRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.GraduationAnswersDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationAnswersDto;
import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationMapper;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import com.egroup.creawmerl.pillars.wee.service.GrantApplicationIntakeService;
import com.egroup.creawmerl.pillars.wee.service.GrantApplicationQueryService;
import com.egroup.creawmerl.pillars.wee.service.GrantFieldApplicationService;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.support.SignedInUser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("WEE field forms and graduation approval")
class WeeFieldRecordCaptureTest {

    private static final int PARTICIPANT = 12;
    private static final int ENROLLMENT = 30;
    private static final int WEE = 2;
    private static final int OFFICER = 4;
    private static final int LEAD = 5;
    private static final UUID CLIENT_ID = UUID.fromString("c3f0a1b2-3c4d-4e5f-8a9b-0c1d2e3f4a5b");
    private static final Instant OCCURRED = Instant.parse("2026-10-28T22:30:00Z");
    private static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    @Mock private WeeEnrollmentAccess enrollmentAccess;
    @Mock private WeeBdsVisitRepository visitRepository;
    @Mock private WeeGraduationRepository graduationRepository;
    @Mock private WeeGrantApplicationRepository applicationRepository;
    @Mock private GrantApplicationQueryService grantQueryService;
    @Mock private GrantApplicationIntakeService intakeService;
    @Mock private DocumentCaptureService documentCaptureService;
    @Mock private DocumentQueryService documentQueryService;
    @Mock private StageEngine stageEngine;
    @Mock private LiveEnrollmentService liveEnrollments;
    @Mock private ParticipantDirectoryService participantDirectory;
    @Mock private UserDirectoryService userDirectoryService;

    private BdsVisitService visitService;
    private GraduationFieldService graduationFieldService;
    private GraduationApprovalService approvalService;
    private GrantFieldApplicationService grantFieldService;

    @BeforeEach
    void setUp() {
        BdsMapper bdsMapper = new BdsMapper();
        visitService = new BdsVisitService(visitRepository, graduationRepository, enrollmentAccess,
                grantQueryService, stageEngine, bdsMapper);
        graduationFieldService = new GraduationFieldService(graduationRepository, enrollmentAccess,
                documentCaptureService,
                documentQueryService, stageEngine, bdsMapper);
        GraduationQueryService queryService = new GraduationQueryService(graduationRepository, liveEnrollments, participantDirectory,
                userDirectoryService, bdsMapper);
        approvalService = new GraduationApprovalService(graduationRepository, queryService, Clock.fixed(OCCURRED, ZoneOffset.UTC));
        grantFieldService = new GrantFieldApplicationService(applicationRepository, intakeService, enrollmentAccess,
                documentCaptureService, documentQueryService, stageEngine, new GrantApplicationMapper());

        SignedInUser.signIn(OFFICER);
        when(enrollmentAccess.requireParticipantWEEEnrollment(PARTICIPANT, "WEE"))
                .thenReturn(new LiveEnrollmentDto(ENROLLMENT, PARTICIPANT, WEE, 55, null));
        when(visitRepository.findByClientId(anyString())).thenReturn(Optional.empty());
        when(applicationRepository.findByClientId(anyString())).thenReturn(Optional.empty());
        when(graduationRepository.findByEnrollmentId(ENROLLMENT)).thenReturn(Optional.empty());
        when(visitRepository.saveAndFlush(any(WeeBdsVisit.class))).thenAnswer(call -> {
            WeeBdsVisit visit = call.getArgument(0);
            visit.setId(77);
            return visit;
        });
        when(liveEnrollments.findParticipantIds(anyCollection())).thenReturn(Map.of(ENROLLMENT, PARTICIPANT));
    }

    private static BdsVisitRequestDto visitRequest(final String answers) throws Exception {
        return BdsVisitRequestDto.builder().clientId(CLIENT_ID).occurredAt(OCCURRED)
                .answers(JSON.readValue(answers, BdsVisitAnswersDto.class)).build();
    }

    private static GraduationRequestDto graduationRequest(final String answers) throws Exception {
        return GraduationRequestDto.builder().clientId(CLIENT_ID).occurredAt(OCCURRED)
                .answers(JSON.readValue(answers, GraduationAnswersDto.class)).build();
    }

    private static GrantApplicationRequestDto applicationRequest(final String answers) throws Exception {
        return GrantApplicationRequestDto.builder().clientId(CLIENT_ID).occurredAt(OCCURRED)
                .answers(JSON.readValue(answers, GrantApplicationAnswersDto.class)).build();
    }

    private WeeGraduation graduation(final GraduationStatus status, final Integer recommendedBy) {
        WeeGraduation graduation = new WeeGraduation();
        graduation.setId(8);
        graduation.setEnrollmentId(ENROLLMENT);
        graduation.setGraduationStatus(status);
        graduation.setRecommendedBy(recommendedBy);
        when(graduationRepository.findByEnrollmentId(ENROLLMENT)).thenReturn(Optional.of(graduation));
        when(graduationRepository.findByIdAndDeletedFalse(8)).thenReturn(Optional.of(graduation));
        return graduation;
    }

    @Test
    @DisplayName("a BDS visit is numbered per enrolment, follows the award, and works out the follow-up date in Nairobi")
    void visit() throws Exception {
        when(visitRepository.findLastVisitNo(ENROLLMENT)).thenReturn(2);
        when(grantQueryService.findAwardIdOfEnrollment(ENROLLMENT)).thenReturn(Optional.of(4));

        var result = visitService.recordVisit(PARTICIPANT, "WEE", visitRequest(
                "{\"businessStatus\":\"OPERATING\",\"revenueTrend\":\"UP\",\"nextFollowUp\":\"WEEKS_2\",\"mentor\":\" Dennis \"}"));

        ArgumentCaptor<WeeBdsVisit> saved = ArgumentCaptor.forClass(WeeBdsVisit.class);
        verify(visitRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getVisitNo()).isEqualTo(3);
        assertThat(saved.getValue().getGrantAwardId()).isEqualTo(4);
        assertThat(saved.getValue().getMentorName()).isEqualTo("Dennis");
        assertThat(saved.getValue().getNextFollowUpDate()).isEqualTo(LocalDate.of(2026, 11, 12));
        assertThat(result.isCreated()).isTrue();
        verify(stageEngine).recordActivity(ENROLLMENT, OCCURRED);
        verify(graduationRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("recommending graduation creates it, leaves one under way alone, and reopens a rejected one")
    void recommendation() throws Exception {
        String recommend = "{\"businessStatus\":\"OPERATING\",\"revenueTrend\":\"UP\",\"recommendForGraduation\":true}";
        visitService.recordVisit(PARTICIPANT, "WEE", visitRequest(recommend));
        ArgumentCaptor<WeeGraduation> created = ArgumentCaptor.forClass(WeeGraduation.class);
        verify(graduationRepository).saveAndFlush(created.capture());
        assertThat(created.getValue().getGraduationStatus()).isEqualTo(GraduationStatus.RECOMMENDED);
        assertThat(created.getValue().getRecommendedBy()).isEqualTo(OFFICER);
        assertThat(created.getValue().getRecommendedInBdsVisitId()).isEqualTo(77);

        WeeGraduation approved = graduation(GraduationStatus.APPROVED, OFFICER);
        visitService.recordVisit(PARTICIPANT, "WEE", visitRequest(recommend));
        assertThat(approved.getGraduationStatus()).isEqualTo(GraduationStatus.APPROVED);

        WeeGraduation rejected = graduation(GraduationStatus.REJECTED, OFFICER);
        rejected.setRejectionReason("Not yet trading");
        visitService.recordVisit(PARTICIPANT, "WEE", visitRequest(recommend));
        assertThat(rejected.getGraduationStatus()).isEqualTo(GraduationStatus.RECOMMENDED);
        assertThat(rejected.getRejectionReason()).isNull();
    }

    @Test
    @DisplayName("the pillar lead approves or rejects a recommendation, but never their own (403), and only once (422)")
    void approval() {
        WeeGraduation recommended = graduation(GraduationStatus.RECOMMENDED, OFFICER);
        assertThatThrownBy(() -> approvalService.approve(8)).isInstanceOf(ForbiddenException.class);

        SignedInUser.signIn(LEAD);
        approvalService.approve(8);
        assertThat(recommended.getGraduationStatus()).isEqualTo(GraduationStatus.APPROVED);
        assertThat(recommended.getApprovedBy()).isEqualTo(LEAD);
        assertThat(recommended.getApprovedAt()).isEqualTo(OCCURRED);
        assertThatThrownBy(() -> approvalService.reject(8, new GraduationRejectionDto("Late"))).isInstanceOf(ValidationException.class);

        WeeGraduation another = graduation(GraduationStatus.RECOMMENDED, OFFICER);
        approvalService.reject(8, new GraduationRejectionDto(" Not yet trading "));
        assertThat(another.getGraduationStatus()).isEqualTo(GraduationStatus.REJECTED);
        assertThat(another.getRejectionReason()).isEqualTo("Not yet trading");
    }

    @Test
    @DisplayName("the graduation form is locked (422 FORM_LOCKED) until approval, then graduates, attaches the certificate and moves the stage")
    void graduationForm() throws Exception {
        String answers = "{\"graduationDate\":\"2026-10-28\",\"businessStatusAtExit\":\"OPERATING\",\"monthlyRevenueAtExit\":31000}";
        assertThatThrownBy(() -> graduationFieldService.recordGraduation(PARTICIPANT, "WEE", graduationRequest(answers)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FORM_LOCKED));
        graduation(GraduationStatus.RECOMMENDED, OFFICER);
        assertThatThrownBy(() -> graduationFieldService.recordGraduation(PARTICIPANT, "WEE", graduationRequest(answers)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FORM_LOCKED));

        WeeGraduation approved = graduation(GraduationStatus.APPROVED, OFFICER);
        var result = graduationFieldService.recordGraduation(PARTICIPANT, "WEE", graduationRequest(answers));

        assertThat(approved.getGraduationStatus()).isEqualTo(GraduationStatus.GRADUATED);
        assertThat(approved.getMonthlyRevenueAtExit()).isEqualByComparingTo("31000");
        assertThat(result.isCreated()).isTrue();
        verify(documentCaptureService).attachFieldDocuments(any(), eq("WEE_GRADUATION"), eq(WEE), eq(List.of()));
        verify(stageEngine).advanceTo(ENROLLMENT, "GRADUATION", SourceChannel.MOBILE, OCCURRED);

        assertThat(graduationFieldService.recordGraduation(PARTICIPANT, "WEE", graduationRequest(answers)).isCreated()).isFalse();
    }

    @Test
    @DisplayName("a field grant application lands ACTIVE under the project sent, moves the stage, and is one per enrolment")
    void grantApplication() throws Exception {
        when(applicationRepository.saveAndFlush(any(WeeGrantApplication.class))).thenAnswer(call -> {
            WeeGrantApplication saved = call.getArgument(0);
            saved.setId(9);
            return saved;
        });
        String answers = "{\"projectId\":1,\"requestedAmount\":40000}";

        var result = grantFieldService.recordApplication(PARTICIPANT, "WEE", applicationRequest(answers));

        ArgumentCaptor<WeeGrantApplication> saved = ArgumentCaptor.forClass(WeeGrantApplication.class);
        verify(applicationRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo("ACTIVE");
        assertThat(saved.getValue().getEnrollmentId()).isEqualTo(ENROLLMENT);
        assertThat(saved.getValue().getRequestedAmount()).isEqualByComparingTo(new BigDecimal("40000"));
        assertThat(result.isCreated()).isTrue();
        verify(stageEngine).advanceTo(ENROLLMENT, "GRANT_APPLICATION", SourceChannel.MOBILE, OCCURRED);

        when(applicationRepository.existsByEnrollmentIdAndDeletedFalseAndStatusNot(ENROLLMENT, "DECLINED")).thenReturn(true);
        assertThatThrownBy(() -> grantFieldService.recordApplication(PARTICIPANT, "WEE", applicationRequest(answers)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));

        WeeGrantApplication earlier = saved.getValue();
        when(applicationRepository.findByClientId(CLIENT_ID.toString())).thenReturn(Optional.of(earlier));
        assertThat(grantFieldService.recordApplication(PARTICIPANT, "WEE", applicationRequest(answers)).isCreated()).isFalse();
    }
}
