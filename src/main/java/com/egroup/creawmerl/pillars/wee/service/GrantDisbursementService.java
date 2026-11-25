package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.CreateGrantDisbursementDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantDisbursementResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.UpdateGrantDisbursementDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantAwardMapper;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantAward;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantDisbursement;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantDisbursementRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Records and corrects payments on an approved application's award. Each payment is more than 0,
 * all payments together never exceed the award, and a payment stays on its award.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrantDisbursementService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final WeeGrantDisbursementRepository disbursementRepository;
    private final GrantAwardService awardService;
    private final GrantAwardMapper awardMapper;

    /** A new payment; 404 without an approved award, 422 when it takes the total past the award. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public GrantDisbursementResponseDto createDisbursement(final int applicationId, final CreateGrantDisbursementDto dto) {
        WeeGrantAward award = awardService.findAward(applicationId);
        requireWithinAward(award, disbursementRepository.sumPaid(award.getId()).add(dto.amount()));
        WeeGrantDisbursement payment = new WeeGrantDisbursement();
        payment.setGrantId(award.getId());
        payment.setAmount(dto.amount());
        payment.setPercentageOfTotal(percentageOf(dto.amount(), award));
        payment.setDisbursementDate(dto.disbursementDate());
        payment.setNotes(trimToNull(dto.notes()));
        disbursementRepository.saveAndFlush(payment);
        log.info("[WEE][Disbursement] payment recorded: disbursementId={}, awardId={}, applicationId={}", payment.getId(), award.getId(), applicationId);
        return awardMapper.toDto(payment);
    }

    /** The corrected payment; 404 when it isn't one of this application's payments, 422 as above. */
    @Auditable(payloadIndex = 2)
    @Transactional
    public GrantDisbursementResponseDto updateDisbursement(final int applicationId, final int disbursementId, final UpdateGrantDisbursementDto dto) {
        WeeGrantAward award = awardService.findAward(applicationId);
        WeeGrantDisbursement payment = disbursementRepository.findByIdAndDeletedFalse(disbursementId)
                .filter(found -> found.getGrantId().equals(award.getId()))
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (dto.amount() != null) {
            BigDecimal othersPaid = disbursementRepository.sumPaid(award.getId()).subtract(payment.getAmount());
            requireWithinAward(award, othersPaid.add(dto.amount()));
            payment.setAmount(dto.amount());
            payment.setPercentageOfTotal(percentageOf(dto.amount(), award));
        }
        if (dto.disbursementDate() != null) payment.setDisbursementDate(dto.disbursementDate());
        if (dto.notes() != null) payment.setNotes(trimToNull(dto.notes()));
        disbursementRepository.saveAndFlush(payment);
        log.info("[WEE][Disbursement] payment updated: disbursementId={}, awardId={}, amountChanged={}", disbursementId, award.getId(), dto.amount() != null);
        return awardMapper.toDto(payment);
    }

    private static void requireWithinAward(final WeeGrantAward award, final BigDecimal totalPaid) {
        if (totalPaid.compareTo(award.getAmountAwarded()) > 0) {
            throw ValidationException.field("amount", "Payments can't add up to more than the award.");
        }
    }

    /** A payment's share of the award, in percent to 2 decimals. */
    static BigDecimal percentageOf(final BigDecimal amount, final WeeGrantAward award) {
        return amount.multiply(HUNDRED).divide(award.getAmountAwarded(), 2, RoundingMode.HALF_UP);
    }
}
