package com.stride.onboarding.merchant.dto;
import java.util.List;

/** The four stage columns shown on the onboarding board. */
public record MerchantBoardDto(List<StageColumn> stages) {
    public record StageColumn(String stage, long total, List<MerchantRowDto> items) {
    }
}
