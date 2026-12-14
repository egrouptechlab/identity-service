package com.stride.identity.merchant.model;

import com.stride.identity.merchant.dto.MerchantProfileResponse;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * Who did what on one merchant's profile, read once from the audit log so the profile needs no query
 * per document or check. Each map is subject id -> name of whoever last did that action to it; a
 * subject with no matching audit row is absent.
 */
@Value
@Builder
public class MerchantProfileActors {
    /** Who created the merchant, or {@code null} when no creation row exists. */
    MerchantProfileResponse.Actor createdBy;
    /** Who made the latest KYB decision, or {@code null} before the first one. */
    MerchantProfileResponse.Actor kybDecidedBy;
    /** Document id -> uploader. */
    Map<Long, String> uploadedBy;
    /** Document id -> reviewer. */
    Map<Long, String> reviewedBy;
    /** Check id -> who recorded a manual check. */
    Map<Long, String> checkedBy;
}
