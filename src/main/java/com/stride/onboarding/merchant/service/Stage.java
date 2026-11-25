package com.stride.onboarding.merchant.service;

import com.stride.onboarding.shared.exception.ValidationException;
import java.util.Arrays;

/**
 * A merchant's onboarding stage, in board order. Derived on every read, never stored (spec's
 * domain model -> merchant stage).
 */
public enum Stage {
    CAPTURED,
    KYB_IN_REVIEW,
    CONFIGURING,
    LIVE;

    /** The stage named in a {@code ?stage=} filter. */
    public static Stage fromQueryValue(final String value) {
        return Arrays.stream(values())
                .filter(stage -> stage.name().equals(value))
                .findFirst()
                .orElseThrow(() -> ValidationException.field("stage", "Use CAPTURED, KYB_IN_REVIEW, CONFIGURING or LIVE."));
    }
}
