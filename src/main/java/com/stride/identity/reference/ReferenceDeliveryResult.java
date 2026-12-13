package com.stride.identity.reference;

import java.util.Map;

/** Per-service result for a UI-triggered delivery; a failed target can be retried. */
public record ReferenceDeliveryResult(String kind, String code, Map<String, String> currency,
                                      Map<String, String> country) {
}
