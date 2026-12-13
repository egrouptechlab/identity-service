package com.stride.identity.merchant.model;

import lombok.Builder;
import lombok.Value;

/** The counts one merchant list row shows, loaded once per page. */
@Value
@Builder
public class MerchantRowCounts {
    long documents;
    long documentsAwaitingReview;
    long people;
    long users;
}
