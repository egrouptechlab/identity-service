package com.stride.identity.merchant.dto;

import java.util.Map;
import lombok.Value;

/** Each service's result for an on-demand resync the back office started. */
@Value
public class MerchantSyncResult {
    Long organisationId;
    Map<String, String> results;
}
