package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.FeatureState;
import com.stride.onboarding.shared.model.StatusCodes;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * {@code stage} and {@code effective_status}: derived on every read, never stored, never accepted
 * in a request body (spec's domain model; `references/domain.md` -> Derived fields). A pure
 * function over the three query results `references/sql-templates.md` names (KYB status, document
 * count, feature rows) — no database, no Spring context, needed to test it.
 *
 * <p>Two gaps the spec's stage definition doesn't name an outcome for, resolved here and worth
 * revisiting once ONB-06 is built: a KYB-{@code ACTIVE} merchant with no feature configured yet,
 * and a {@code REJECTED} merchant — both read as {@code CONFIGURING}, the closest named stage,
 * rather than inventing a fifth one.</p>
 */
@UtilityClass
public class MerchantStatusCalculator {

    public Stage stage(final String kybStatus, final int documentCount, final List<FeatureState> features) {
        if (StatusCodes.PENDING.equals(kybStatus)) {
            return documentCount > 0 ? Stage.KYB_IN_REVIEW : Stage.CAPTURED;
        }
        boolean anyLive = features.stream().anyMatch(f -> StatusCodes.ACTIVE.equals(f.status()) && f.synced() && f.liveInService());
        return anyLive ? Stage.LIVE : Stage.CONFIGURING;
    }

    public EffectiveStatus effectiveStatus(final boolean deleted, final String organisationStatus, final String kybStatus,
                                            final List<FeatureState> features) {
        if (deleted) {
            return EffectiveStatus.CLOSED;
        }
        if (StatusCodes.PENDING.equals(organisationStatus)) {
            return EffectiveStatus.KYB_PENDING;
        }
        if (!StatusCodes.ACTIVE.equals(organisationStatus)) {
            return EffectiveStatus.valueOf(organisationStatus);
        }
        if (!StatusCodes.ACTIVE.equals(kybStatus)) {
            return EffectiveStatus.KYB_PENDING;
        }
        boolean everyFeatureSuspended = !features.isEmpty()
                && features.stream().allMatch(f -> StatusCodes.SUSPENDED.equals(f.status()));
        return everyFeatureSuspended ? EffectiveStatus.SUSPENDED : EffectiveStatus.ACTIVE;
    }
}
