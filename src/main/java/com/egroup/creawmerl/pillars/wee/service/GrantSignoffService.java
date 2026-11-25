package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantDecisionDto;
import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantAward;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantAwardRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantDisbursementRepository;
import com.egroup.creawmerl.pillars.wee.repository.GrantReportRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

import static com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus.ACTIVE;
import static com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus.APPROVED;
import static com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus.DECLINED;
import static com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus.PREPARED;
import static com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus.REVIEWED;

/**
 * The sign-off workflow (portal contract, Sign-off workflow): {@code ACTIVE} → {@code PREPARED} →
 * {@code REVIEWED} → {@code APPROVED}, one step at a time, each by someone who signed no earlier
 * step. {@code DECLINED} is final and possible before approval; a step can be sent back with a
 * reason. The route checks the prepare, review and approve codes; decline and send-back depend on
 * the step, so they are checked here.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrantSignoffService {

    private final WeeGrantApplicationRepository applicationRepository;
    private final WeeGrantAwardRepository awardRepository;
    private final WeeGrantDisbursementRepository disbursementRepository;
    private final GrantReportRepository reportRepository;
    private final GrantApplicationQueryService queryService;
    private final GrantAccess access;
    private final Clock clock;

    /** {@code ACTIVE} → {@code PREPARED}. */
    @Auditable(payloadIndex = -1)
    @Transactional
    public GrantApplicationResponseDto prepare(final int applicationId) {
        WeeGrantApplication application = findAt(applicationId, ACTIVE, "prepared");
        application.setApplicationStatus(PREPARED);
        application.setPreparedBy(CurrentUser.requireId());
        application.setPreparedAt(clock.instant());
        return save(application);
    }

    /** {@code PREPARED} → {@code REVIEWED}; 403 for the preparer. */
    @Auditable(payloadIndex = -1)
    @Transactional
    public GrantApplicationResponseDto review(final int applicationId) {
        WeeGrantApplication application = findAt(applicationId, PREPARED, "reviewed");
        access.requireNotSignedBefore("You prepared this application, so someone else reviews it.", application.getPreparedBy());
        application.setApplicationStatus(REVIEWED);
        application.setReviewedBy(CurrentUser.requireId());
        application.setReviewedAt(clock.instant());
        return save(application);
    }

    /** {@code REVIEWED} → {@code APPROVED}, creating the award for the requested amount; 403 for the preparer or reviewer. */
    @Auditable(payloadIndex = -1)
    @Transactional
    public GrantApplicationResponseDto approve(final int applicationId) {
        WeeGrantApplication application = findAt(applicationId, REVIEWED, "approved");
        access.requireNotSignedBefore("You signed an earlier step, so someone else approves this application.",
                application.getPreparedBy(), application.getReviewedBy());
        application.setApplicationStatus(APPROVED);
        application.setApprovedBy(CurrentUser.requireId());
        application.setApprovedAt(clock.instant());
        applicationRepository.saveAndFlush(application);
        awardRepository.saveAndFlush(newAward(application));
        log.info("[WEE][GrantSignoff] application approved and award created: applicationId={}", applicationId);
        return queryService.toResponseDto(application);
    }

    /** Declines a pending application, with the next step's code; 403 for someone who signed an earlier step. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public GrantApplicationResponseDto decline(final int applicationId, final GrantDecisionDto dto) {
        WeeGrantApplication application = queryService.findApplication(applicationId);
        GrantApplicationStatus status = application.getApplicationStatus();
        if (status == APPROVED || status == DECLINED) {
            throw ValidationException.field("status", "Only an application still being signed off can be declined.");
        }
        access.requireStep(nextStepCode(status));
        access.requireNotSignedBefore("You signed an earlier step, so someone else decides this application.",
                application.getPreparedBy(), application.getReviewedBy());
        application.setApplicationStatus(DECLINED);
        application.setStatusDescription(dto.reason().trim());
        return save(application);
    }

    /**
     * Sends a signed step back with a reason, with that step's code: {@code PREPARED} → {@code ACTIVE},
     * {@code REVIEWED} → {@code PREPARED}, {@code APPROVED} → {@code REVIEWED}. Undoing an approval removes
     * the award and its report periods, and is refused once payments or submitted reports exist.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public GrantApplicationResponseDto sendBack(final int applicationId, final GrantDecisionDto dto) {
        WeeGrantApplication application = queryService.findApplication(applicationId);
        switch (application.getApplicationStatus()) {
            case PREPARED -> {
                access.requireStep(PermissionCode.GRANT_PREPARE);
                application.setApplicationStatus(ACTIVE);
                application.setPreparedBy(null);
                application.setPreparedAt(null);
            }
            case REVIEWED -> {
                access.requireStep(PermissionCode.GRANT_REVIEW);
                application.setApplicationStatus(PREPARED);
                application.setReviewedBy(null);
                application.setReviewedAt(null);
            }
            case APPROVED -> {
                access.requireStep(PermissionCode.GRANT_APPROVE);
                removeAward(application);
                application.setApplicationStatus(REVIEWED);
                application.setApprovedBy(null);
                application.setApprovedAt(null);
            }
            default -> throw ValidationException.field("status", "Only a signed step can be sent back.");
        }
        application.setStatusDescription(dto.reason().trim());
        return save(application);
    }

    private WeeGrantApplication findAt(final int applicationId, final GrantApplicationStatus required, final String step) {
        WeeGrantApplication application = queryService.findApplication(applicationId);
        if (application.getApplicationStatus() != required) {
            throw ValidationException.field("status", "Only a " + required.name() + " application can be " + step + ".");
        }
        return application;
    }

    /** The code that takes the step after {@code status}, which declining needs. */
    private static PermissionCode nextStepCode(final GrantApplicationStatus status) {
        return switch (status) {
            case ACTIVE -> PermissionCode.GRANT_PREPARE;
            case PREPARED -> PermissionCode.GRANT_REVIEW;
            default -> PermissionCode.GRANT_APPROVE;
        };
    }

    /** The award for the requested amount; the application's earlier award, removed by a send-back, comes back. */
    private WeeGrantAward newAward(final WeeGrantApplication application) {
        WeeGrantAward award = awardRepository.findByApplicationId(application.getId()).orElseGet(WeeGrantAward::new);
        award.setApplicationId(application.getId());
        award.setAmountAwarded(application.getRequestedAmount());
        award.setDeleted(false);
        return award;
    }

    private void removeAward(final WeeGrantApplication application) {
        WeeGrantAward award = awardRepository.findByApplicationIdAndDeletedFalse(application.getId()).orElse(null);
        if (award == null) return;
        if (disbursementRepository.existsByGrantIdAndDeletedFalse(award.getId())
                || reportRepository.existsByGrantAwardIdAndDeletedFalseAndSubmittedDateNotNull(award.getId())) {
            throw ValidationException.field("status", "Payments or submitted reports exist, so the approval can't be sent back.");
        }
        reportRepository.findByGrantAwardIdAndDeletedFalseOrderByDueDateAscIdAsc(award.getId()).forEach(report -> report.setDeleted(true));
        award.setDeleted(true);
        awardRepository.saveAndFlush(award);
        log.info("[WEE][GrantSignoff] award removed by sending the approval back: awardId={}, applicationId={}", award.getId(), application.getId());
    }

    private GrantApplicationResponseDto save(final WeeGrantApplication application) {
        applicationRepository.saveAndFlush(application);
        log.info("[WEE][GrantSignoff] application status changed: applicationId={}, status={}", application.getId(), application.getApplicationStatus());
        return queryService.toResponseDto(application);
    }
}
