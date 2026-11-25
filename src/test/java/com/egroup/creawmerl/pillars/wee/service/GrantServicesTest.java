package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.CreateGrantApplicationDto;
import com.egroup.creawmerl.pillars.wee.dto.CreateGrantDisbursementDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationFiltersDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantDecisionDto;
import com.egroup.creawmerl.pillars.wee.dto.UpdateGrantAwardDto;
import com.egroup.creawmerl.pillars.wee.dto.UpdateGrantDisbursementDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationMapper;
import com.egroup.creawmerl.pillars.wee.mapper.GrantAwardMapper;
import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantAward;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantDisbursement;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantAwardRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantDisbursementRepository;
import com.egroup.creawmerl.pillars.wee.service.GrantAccess;
import com.egroup.creawmerl.pillars.wee.service.GrantApplicationIntakeService;
import com.egroup.creawmerl.pillars.wee.service.GrantApplicationQueryService;
import com.egroup.creawmerl.pillars.wee.service.GrantAwardService;
import com.egroup.creawmerl.pillars.wee.service.GrantDisbursementService;
import com.egroup.creawmerl.pillars.wee.service.GrantSignoffService;
import com.egroup.creawmerl.pillars.wee.mapper.GrantReportMapper;
import com.egroup.creawmerl.pillars.wee.model.GrantReport;
import com.egroup.creawmerl.pillars.wee.repository.GrantReportRepository;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.support.SignedInUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("WEE grant services: applications, sign-off, the award and payments")
class GrantServicesTest {

    private static final int WEE = 2;
    private static final int PROJECT = 1;
    private static final int APPLICATION = 9;
    private static final int AWARD = 4;
    private static final int PREPARER = 11;
    private static final int REVIEWER = 12;
    private static final int APPROVER = 13;
    private static final Instant NOW = Instant.parse("2026-10-29T09:00:00Z");

    @Mock private WeeGrantApplicationRepository applicationRepository;
    @Mock private WeeGrantAwardRepository awardRepository;
    @Mock private WeeGrantDisbursementRepository disbursementRepository;
    @Mock private GrantReportRepository reportRepository;
    @Mock private ProjectService projectService;
    @Mock private ParticipantDirectoryService participantDirectory;
    @Mock private UserDirectoryService userDirectoryService;
    @Mock private DocumentQueryService documentQueryService;
    @Mock private AuditLogService auditLogService;
    @Mock private PillarService pillarService;
    @Mock private PermissionEvaluator permissionEvaluator;

    private GrantApplicationQueryService queryService;
    private GrantApplicationIntakeService intakeService;
    private GrantSignoffService signoffService;
    private GrantAwardService awardService;
    private GrantDisbursementService disbursementService;
    private WeeGrantApplication application;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        GrantAccess access = new GrantAccess(pillarService, permissionEvaluator);
        GrantAwardMapper awardMapper = new GrantAwardMapper();
        queryService = new GrantApplicationQueryService(applicationRepository, awardRepository, disbursementRepository,
                reportRepository, projectService, participantDirectory, userDirectoryService, documentQueryService, auditLogService,
                access, new GrantApplicationMapper(), awardMapper, new GrantReportMapper());
        intakeService = new GrantApplicationIntakeService(applicationRepository, queryService, access, projectService,
                participantDirectory, new GrantApplicationMapper(), clock);
        signoffService = new GrantSignoffService(applicationRepository, awardRepository, disbursementRepository,
                reportRepository, queryService, access, clock);
        awardService = new GrantAwardService(awardRepository, disbursementRepository, queryService, access);
        disbursementService = new GrantDisbursementService(disbursementRepository, awardService, awardMapper);

        when(pillarService.findActivePillarId("WEE")).thenReturn(Optional.of(WEE));
        when(permissionEvaluator.holds(any(), eq(WEE))).thenReturn(true);
        when(projectService.isActiveProjectOf(PROJECT, WEE)).thenReturn(true);
        when(projectService.findSnapshots(anyCollection())).thenReturn(Map.of());
        when(participantDirectory.isLiveParticipant(anyInt())).thenReturn(true);
        when(disbursementRepository.sumPaid(anyInt())).thenReturn(BigDecimal.ZERO);
        when(applicationRepository.saveAndFlush(any(WeeGrantApplication.class))).thenAnswer(call -> {
            WeeGrantApplication saved = call.getArgument(0);
            if (saved.getId() == null) saved.setId(APPLICATION);
            return saved;
        });
        when(awardRepository.saveAndFlush(any(WeeGrantAward.class))).thenAnswer(call -> call.getArgument(0));
        application = stored(GrantApplicationStatus.ACTIVE);
    }

    private WeeGrantApplication stored(final GrantApplicationStatus status) {
        WeeGrantApplication row = new WeeGrantApplication();
        row.setId(APPLICATION);
        row.setProjectId(PROJECT);
        row.setParticipantId(3);
        row.setRequestedAmount(new BigDecimal("50000.00"));
        row.setApplicationStatus(status);
        when(applicationRepository.findByIdAndDeletedFalse(APPLICATION)).thenReturn(Optional.of(row));
        return row;
    }

    private WeeGrantAward award(final String amount) {
        WeeGrantAward award = new WeeGrantAward();
        award.setId(AWARD);
        award.setApplicationId(APPLICATION);
        award.setAmountAwarded(new BigDecimal(amount));
        when(awardRepository.findByApplicationIdAndDeletedFalse(APPLICATION)).thenReturn(Optional.of(award));
        return award;
    }

    private static GrantDecisionDto because(final String reason) {
        return new GrantDecisionDto(reason);
    }

    @Nested
    @DisplayName("creating")
    class Creating {

        @Test
        @DisplayName("an application is ACTIVE for one participant or one organisation, under an active WEE project")
        void create() {
            assertThat(intakeService.createApplication(CreateGrantApplicationDto.builder()
                    .projectId(PROJECT)
                    .participantId(3)
                    .requestedAmount(new BigDecimal("40000"))
                    .notes(" Shop ")
                    .build())
                    .getStatus()).isEqualTo(GrantApplicationStatus.ACTIVE);

            assertThatThrownBy(() -> intakeService.createApplication(CreateGrantApplicationDto.builder()
                    .projectId(PROJECT)
                    .participantId(3)
                    .organisationId(5)
                    .requestedAmount(BigDecimal.TEN)
                    .build()))
                    .isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> intakeService.createApplication(CreateGrantApplicationDto.builder()
                    .projectId(7)
                    .participantId(3)
                    .requestedAmount(BigDecimal.TEN)
                    .build()))
                    .isInstanceOf(ValidationException.class);
        }

        @Test
        @DisplayName("starting PREPARED records the creator as preparer, and needs GRANT_PREPARE (403 otherwise)")
        void createPrepared() {
            SignedInUser.signIn(PREPARER);
            var created = intakeService.createApplication(CreateGrantApplicationDto.builder()
                    .projectId(PROJECT)
                    .participantId(3)
                    .requestedAmount(BigDecimal.TEN)
                    .status(GrantApplicationStatus.PREPARED)
                    .build());
            assertThat(created.getStatus()).isEqualTo(GrantApplicationStatus.PREPARED);
            assertThat(created.getPreparedBy()).isEqualTo(PREPARER);

            when(permissionEvaluator.holds(PermissionCode.GRANT_PREPARE, WEE)).thenReturn(false);
            assertThatThrownBy(() -> intakeService.createApplication(CreateGrantApplicationDto.builder()
                    .projectId(PROJECT)
                    .participantId(3)
                    .requestedAmount(BigDecimal.TEN)
                    .status(GrantApplicationStatus.PREPARED)
                    .build()))
                    .isInstanceOf(ForbiddenException.class);
        }
    }

    @Nested
    @DisplayName("signing off")
    class SigningOff {

        @Test
        @DisplayName("each step only from the one before it (422 otherwise), recording who took it")
        void inOrder() {
            SignedInUser.signIn(PREPARER);
            signoffService.prepare(APPLICATION);
            assertThat(application.getApplicationStatus()).isEqualTo(GrantApplicationStatus.PREPARED);
            assertThat(application.getPreparedBy()).isEqualTo(PREPARER);
            assertThat(application.getPreparedAt()).isEqualTo(NOW);

            assertThatThrownBy(() -> signoffService.approve(APPLICATION)).isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> signoffService.prepare(APPLICATION)).isInstanceOf(ValidationException.class);
        }

        @Test
        @DisplayName("the preparer can't review, and neither the preparer nor the reviewer can approve (403)")
        void makerChecker() {
            application.setApplicationStatus(GrantApplicationStatus.PREPARED);
            application.setPreparedBy(PREPARER);
            SignedInUser.signIn(PREPARER);
            assertThatThrownBy(() -> signoffService.review(APPLICATION)).isInstanceOf(ForbiddenException.class);

            SignedInUser.signIn(REVIEWER);
            signoffService.review(APPLICATION);
            assertThat(application.getReviewedBy()).isEqualTo(REVIEWER);
            assertThatThrownBy(() -> signoffService.approve(APPLICATION)).isInstanceOf(ForbiddenException.class);
            SignedInUser.signIn(PREPARER);
            assertThatThrownBy(() -> signoffService.approve(APPLICATION)).isInstanceOf(ForbiddenException.class);
            verify(awardRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("approving creates the award for the requested amount, bringing back one a send-back removed")
        void approve() {
            application.setApplicationStatus(GrantApplicationStatus.REVIEWED);
            application.setPreparedBy(PREPARER);
            application.setReviewedBy(REVIEWER);
            WeeGrantAward removed = new WeeGrantAward();
            removed.setId(AWARD);
            removed.setDeleted(true);
            when(awardRepository.findByApplicationId(APPLICATION)).thenReturn(Optional.of(removed));
            SignedInUser.signIn(APPROVER);

            signoffService.approve(APPLICATION);

            assertThat(application.getApplicationStatus()).isEqualTo(GrantApplicationStatus.APPROVED);
            assertThat(application.getApprovedBy()).isEqualTo(APPROVER);
            assertThat(removed.isDeleted()).isFalse();
            assertThat(removed.getAmountAwarded()).isEqualByComparingTo("50000.00");
            verify(awardRepository).saveAndFlush(removed);
        }

        @Test
        @DisplayName("declining needs the next step's code and a different person, and is final")
        void decline() {
            application.setApplicationStatus(GrantApplicationStatus.PREPARED);
            application.setPreparedBy(PREPARER);
            when(permissionEvaluator.holds(PermissionCode.GRANT_REVIEW, WEE)).thenReturn(false);
            SignedInUser.signIn(REVIEWER);
            assertThatThrownBy(() -> signoffService.decline(APPLICATION, because("Incomplete"))).isInstanceOf(ForbiddenException.class);

            when(permissionEvaluator.holds(PermissionCode.GRANT_REVIEW, WEE)).thenReturn(true);
            SignedInUser.signIn(PREPARER);
            assertThatThrownBy(() -> signoffService.decline(APPLICATION, because("Incomplete"))).isInstanceOf(ForbiddenException.class);

            SignedInUser.signIn(REVIEWER);
            signoffService.decline(APPLICATION, because(" Incomplete "));
            assertThat(application.getApplicationStatus()).isEqualTo(GrantApplicationStatus.DECLINED);
            assertThat(application.getStatusDescription()).isEqualTo("Incomplete");
            assertThatThrownBy(() -> signoffService.decline(APPLICATION, because("Again"))).isInstanceOf(ValidationException.class);
        }

        @Test
        @DisplayName("sending back an approval removes the award and its report periods, unless payments exist (422)")
        void sendBackApproval() {
            application.setApplicationStatus(GrantApplicationStatus.APPROVED);
            application.setApprovedBy(APPROVER);
            award("50000.00");
            when(disbursementRepository.existsByGrantIdAndDeletedFalse(AWARD)).thenReturn(true);
            assertThatThrownBy(() -> signoffService.sendBack(APPLICATION, because("Wrong amount"))).isInstanceOf(ValidationException.class);

            when(disbursementRepository.existsByGrantIdAndDeletedFalse(AWARD)).thenReturn(false);
            GrantReport period = new GrantReport();
            when(reportRepository.findByGrantAwardIdAndDeletedFalseOrderByDueDateAscIdAsc(AWARD)).thenReturn(List.of(period));
            signoffService.sendBack(APPLICATION, because("Wrong amount"));

            assertThat(application.getApplicationStatus()).isEqualTo(GrantApplicationStatus.REVIEWED);
            assertThat(application.getApprovedBy()).isNull();
            assertThat(period.isDeleted()).isTrue();
            verify(awardRepository).saveAndFlush(any(WeeGrantAward.class));
        }

        @Test
        @DisplayName("sending back needs the code of the step being undone, and an ACTIVE application can't be sent back")
        void sendBackCode() {
            application.setApplicationStatus(GrantApplicationStatus.REVIEWED);
            when(permissionEvaluator.holds(PermissionCode.GRANT_REVIEW, WEE)).thenReturn(false);
            assertThatThrownBy(() -> signoffService.sendBack(APPLICATION, because("Recheck"))).isInstanceOf(ForbiddenException.class);

            application.setApplicationStatus(GrantApplicationStatus.ACTIVE);
            assertThatThrownBy(() -> signoffService.sendBack(APPLICATION, because("Recheck"))).isInstanceOf(ValidationException.class);
        }
    }

    @Nested
    @DisplayName("the award and payments")
    class AwardAndPayments {

        @Test
        @DisplayName("the award stays above what is paid and at most the requested amount; payment shares follow it")
        void awardLimits() {
            application.setApplicationStatus(GrantApplicationStatus.APPROVED);
            WeeGrantAward award = award("50000.00");
            WeeGrantDisbursement payment = new WeeGrantDisbursement();
            payment.setAmount(new BigDecimal("10000.00"));
            when(disbursementRepository.sumPaid(AWARD)).thenReturn(new BigDecimal("10000.00"));
            when(disbursementRepository.findByGrantIdAndDeletedFalseOrderByIdAsc(AWARD)).thenReturn(List.of(payment));

            assertThatThrownBy(() -> awardService.updateAward(APPLICATION, new UpdateGrantAwardDto(new BigDecimal("60000"), null, null, null)))
                    .isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> awardService.updateAward(APPLICATION, new UpdateGrantAwardDto(new BigDecimal("5000"), null, null, null)))
                    .isInstanceOf(ValidationException.class);

            awardService.updateAward(APPLICATION, new UpdateGrantAwardDto(new BigDecimal("40000"), null, null, null));
            assertThat(award.getAmountAwarded()).isEqualByComparingTo("40000");
            assertThat(payment.getPercentageOfTotal()).isEqualByComparingTo("25.00");
        }

        @Test
        @DisplayName("correcting the award needs GRANT_APPROVE (403), and an application not approved has none (404)")
        void awardAccess() {
            when(permissionEvaluator.holds(PermissionCode.GRANT_APPROVE, WEE)).thenReturn(false);
            assertThatThrownBy(() -> awardService.updateAward(APPLICATION, new UpdateGrantAwardDto(BigDecimal.ONE, null, null, null)))
                    .isInstanceOf(ForbiddenException.class);

            when(permissionEvaluator.holds(PermissionCode.GRANT_APPROVE, WEE)).thenReturn(true);
            assertThatThrownBy(() -> awardService.updateAward(APPLICATION, new UpdateGrantAwardDto(BigDecimal.ONE, null, null, null)))
                    .isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("payments never add up to more than the award, and stay on their award")
        void payments() {
            application.setApplicationStatus(GrantApplicationStatus.APPROVED);
            award("50000.00");
            when(disbursementRepository.sumPaid(AWARD)).thenReturn(new BigDecimal("45000.00"));
            assertThatThrownBy(() -> disbursementService.createDisbursement(APPLICATION,
                    new CreateGrantDisbursementDto(new BigDecimal("6000"), LocalDate.of(2026, 10, 1), null)))
                    .isInstanceOf(ValidationException.class);

            when(disbursementRepository.saveAndFlush(any(WeeGrantDisbursement.class))).thenAnswer(call -> call.getArgument(0));
            var paid = disbursementService.createDisbursement(APPLICATION, new CreateGrantDisbursementDto(new BigDecimal("5000"), LocalDate.of(2026, 10, 1), " Tranche 3 "));
            assertThat(paid.getPercentageOfTotal()).isEqualByComparingTo("10.00");
            assertThat(paid.getNotes()).isEqualTo("Tranche 3");

            WeeGrantDisbursement elsewhere = new WeeGrantDisbursement();
            elsewhere.setGrantId(AWARD + 1);
            when(disbursementRepository.findByIdAndDeletedFalse(70)).thenReturn(Optional.of(elsewhere));
            assertThatThrownBy(() -> disbursementService.updateDisbursement(APPLICATION, 70, new UpdateGrantDisbursementDto(BigDecimal.ONE, null, null)))
                    .isInstanceOf(NotFoundException.class);
        }
    }

    @Nested
    @DisplayName("reading")
    class Reading {

        @Test
        @DisplayName("the list counts every status for facet=status, and another facet is a 422")
        void list() {
            when(applicationRepository.findWithFilters(any(), any())).thenReturn(new PageImpl<>(List.of(application)));
            when(applicationRepository.countByStatus(isNull())).thenReturn(List.<Object[]>of(new Object[]{"ACTIVE", 3L}));
            GrantApplicationFiltersDto filters = new GrantApplicationFiltersDto();
            filters.setFacet("status");

            var page = queryService.listApplications(filters);

            assertThat(page.getFacets().get("status")).containsEntry("ACTIVE", 3L).containsEntry("APPROVED", 0L);
            assertThat(page.getItems().getFirst().getStageIndex()).isZero();
            filters.setFacet("project");
            assertThatThrownBy(() -> queryService.listApplications(filters)).isInstanceOf(ValidationException.class);
        }

        @Test
        @DisplayName("sign-offs name each signer, with the creation and each step from the audit log")
        void signoffs() {
            application.setPreparedBy(PREPARER);
            when(userDirectoryService.findFullNames(anyCollection())).thenReturn(Map.of(PREPARER, "Grace Wanjiru"));
            when(auditLogService.listHistory(WeeGrantApplication.TABLE, APPLICATION)).thenReturn(List.of(
                    AuditLogResponseDto.builder()
                            .id(1)
                            .entityType("wee_grants")
                            .entityId(APPLICATION)
                            .action("CREATE")
                            .source("HTTP")
                            .performedBy(PREPARER)
                            .performedByName("Grace Wanjiru")
                            .performedAt(NOW)
                            .endpoint("/grants")
                            .build(),
                    AuditLogResponseDto.builder()
                            .id(2)
                            .entityType("wee_grants")
                            .entityId(APPLICATION)
                            .action("UPDATE")
                            .source("HTTP")
                            .performedBy(PREPARER)
                            .performedByName("Grace Wanjiru")
                            .performedAt(NOW)
                            .endpoint("/grants/:id/prepare")
                            .build(),
                    AuditLogResponseDto.builder()
                            .id(3)
                            .entityType("wee_grants")
                            .entityId(APPLICATION)
                            .action("UPDATE")
                            .source("HTTP")
                            .performedBy(7)
                            .performedByName("Amina")
                            .performedAt(NOW)
                            .endpoint("/grants/:id/award")
                            .build()));

            var signoffs = queryService.getSignoffs(APPLICATION);

            assertThat(signoffs.preparedBy()).isEqualTo("Grace Wanjiru");
            assertThat(signoffs.history()).extracting(event -> event.event()).containsExactly("CREATED", "PREPARED");
        }

        @Test
        @DisplayName("an unknown include is a 422")
        void include() {
            assertThatThrownBy(() -> queryService.getApplication(APPLICATION, "payments")).isInstanceOf(ValidationException.class);
        }
    }
}
