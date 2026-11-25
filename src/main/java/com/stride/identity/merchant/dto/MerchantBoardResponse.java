package com.stride.identity.merchant.dto;
import java.util.List;

/** The four stage columns shown on the onboarding board. */
public record MerchantBoardResponse(List<StageColumn> stages) {
    public record StageColumn(String stage, long total, List<MerchantRowResponse> items) {
    }
}
