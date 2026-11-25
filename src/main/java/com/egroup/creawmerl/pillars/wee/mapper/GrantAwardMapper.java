package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.pillars.wee.dto.GrantAwardResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantDisbursementResponseDto;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantAward;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantDisbursement;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** Translates grant awards and their payments into their API shapes. */
@Component
public class GrantAwardMapper {

    public GrantAwardResponseDto toDto(final WeeGrantAward award, final BigDecimal totalPaid) {
        return GrantAwardResponseDto.builder()
                .id(award.getId())
                .createdAt(award.getCreatedAt())
                .updatedAt(award.getUpdatedAt())
                .applicationId(award.getApplicationId())
                .amountAwarded(award.getAmountAwarded())
                .currency(award.getCurrency())
                .businessSector(award.getBusinessSector())
                .contractStart(award.getContractStart())
                .contractEnd(award.getContractEnd())
                .grantLifecycleStatus(award.getGrantLifecycleStatus())
                .contractDocumentId(award.getContractDocumentId())
                .totalPaid(totalPaid)
                .build();
    }

    public GrantDisbursementResponseDto toDto(final WeeGrantDisbursement payment) {
        return GrantDisbursementResponseDto.builder()
                .id(payment.getId())
                .createdAt(payment.getCreatedAt())
                .updatedAt(payment.getUpdatedAt())
                .grantId(payment.getGrantId())
                .amount(payment.getAmount())
                .percentageOfTotal(payment.getPercentageOfTotal())
                .disbursementDate(payment.getDisbursementDate())
                .notes(payment.getNotes())
                .build();
    }
}
