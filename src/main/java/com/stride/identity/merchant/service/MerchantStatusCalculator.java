package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.Stage;
import com.stride.identity.platform.reference.OrganisationProductStatus;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.stride.identity.merchant.model.EffectiveStatus;

import com.stride.identity.merchant.model.FeatureState;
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

    public static Stage stage(OrganisationProductStatus kybStatus, int documentCount, List<FeatureState> features) {
        if (kybStatus == OrganisationProductStatus.PENDING) {
            return documentCount > 0 ? Stage.KYB_IN_REVIEW : Stage.CAPTURED;
        }
        boolean anyLive = features.stream().anyMatch(f -> f.status() == OrganisationProductStatus.ACTIVE && f.synced() && f.liveInService());
        return anyLive ? Stage.LIVE : Stage.CONFIGURING;
    }

    public static EffectiveStatus effectiveStatus(boolean deleted, OrganisationStatus organisationStatus, OrganisationProductStatus kybStatus, List<FeatureState> features) {
        if (deleted) {
            return EffectiveStatus.CLOSED;
        }
        if (organisationStatus == OrganisationStatus.PENDING) {
            return EffectiveStatus.KYB_PENDING;
        }
        if (organisationStatus != OrganisationStatus.ACTIVE) {
            return EffectiveStatus.valueOf(organisationStatus.name());
        }
        if (kybStatus != OrganisationProductStatus.ACTIVE) {
            return EffectiveStatus.KYB_PENDING;
        }
        boolean everyFeatureSuspended = !features.isEmpty() && features.stream().allMatch(f -> f.status() == OrganisationProductStatus.SUSPENDED);
        return everyFeatureSuspended ? EffectiveStatus.SUSPENDED : EffectiveStatus.ACTIVE;
    }
}
