package com.stride.identity.reference;

import java.util.Map;
import lombok.Value;

/** Each service's result for a delivery the back office started; a failed service can be delivered to again. */
@Value
public class ReferenceDeliveryResult {
    String kind;
    String code;
    Map<String, String> currency;
    Map<String, String> country;
}
