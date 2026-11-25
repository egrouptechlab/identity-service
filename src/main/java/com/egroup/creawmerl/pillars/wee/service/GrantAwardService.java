package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GrantAwardResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.UpdateGrantAwardDto;
import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantAward;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantAwardRepository;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantDisbursementRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Corrects an approved application's award: its amount (> 0, at most the requested amount, at least
 * what has been paid; each payment's share follows), business sector and contract dates. Needs
 * {@code GRANT_APPROVE} for WEE.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrantAwardService {

    private final WeeGrantAwardRepository awardRepository;
    private final WeeGrantDisbursementRepository disbursementRepository;
    private final GrantApplicationQueryService queryService;
    private final GrantAccess access;

    /** The corrected award; 404 when the application has none, 403 without {@code GRANT_APPROVE}, 422 when a rule fails. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public GrantAwardResponseDto updateAward(final int applicationId, final UpdateGrantAwardDto dto) {
        access.requireStep(PermissionCode.GRANT_APPROVE);
        WeeGrantAward award = findAward(applicationId);
        if (dto.amountAwarded() != null) {
            requireAmountWithinLimits(award, dto.amountAwarded());
            award.setAmountAwarded(dto.amountAwarded());
            disbursementRepository.findByGrantIdAndDeletedFalseOrderByIdAsc(award.getId())
                    .forEach(payment -> payment.setPercentageOfTotal(GrantDisbursementService.percentageOf(payment.getAmount(), award)));
        }
        if (dto.businessSector() != null) award.setBusinessSector(dto.businessSector());
        if (dto.contractStart() != null) award.setContractStart(dto.contractStart());
        if (dto.contractEnd() != null) award.setContractEnd(dto.contractEnd());
        if (award.getContractStart() != null && award.getContractEnd() != null && award.getContractEnd().isBefore(award.getContractStart())) {
            throw ValidationException.field("contractEnd", "The contract can't end before it starts.");
        }
        awardRepository.saveAndFlush(award);
        log.info("[WEE][GrantAward] award updated: awardId={}, applicationId={}, amountChanged={}", award.getId(), applicationId, dto.amountAwarded() != null);
        return queryService.toAwardDto(award);
    }

    /** The approved application's award, or 404. */
    WeeGrantAward findAward(final int applicationId) {
        WeeGrantApplication application = queryService.findApplication(applicationId);
        if (application.getApplicationStatus() != GrantApplicationStatus.APPROVED) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        return awardRepository.findByApplicationIdAndDeletedFalse(applicationId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    private void requireAmountWithinLimits(final WeeGrantAward award, final BigDecimal amount) {
        WeeGrantApplication application = queryService.findApplication(award.getApplicationId());
        if (amount.compareTo(application.getRequestedAmount()) > 0) {
            throw ValidationException.field("amountAwarded", "The award can't be more than the requested amount.");
        }
        if (amount.compareTo(disbursementRepository.sumPaid(award.getId())) < 0) {
            throw ValidationException.field("amountAwarded", "The award can't be less than what has been paid.");
        }
    }
}
