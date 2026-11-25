package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.MerchantFeature;

import com.stride.identity.merchant.model.Stage;
import com.stride.identity.merchant.model.EffectiveStatus;

import com.stride.identity.merchant.model.FeatureState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MerchantStatusCalculator: stage and effective_status, derived on every read, never stored")
class MerchantStatusCalculatorTest {

    private static final List<FeatureState> NO_FEATURES = List.of();

    @Nested
    @DisplayName("stage")
    class StageTest {

        @Test
        @DisplayName("PENDING KYB, no documents -> CAPTURED")
        void capturedWhenPendingWithNoDocuments() {
            assertThat(MerchantStatusCalculator.stage("PENDING", 0, NO_FEATURES)).isEqualTo(Stage.CAPTURED);
        }

        @Test
        @DisplayName("PENDING KYB, at least one document -> KYB_IN_REVIEW")
        void kybInReviewWhenPendingWithADocument() {
            assertThat(MerchantStatusCalculator.stage("PENDING", 1, NO_FEATURES)).isEqualTo(Stage.KYB_IN_REVIEW);
        }

        @Test
        @DisplayName("ACTIVE KYB, a feature exists but none is live -> CONFIGURING")
        void configuringWhenActiveWithAnInactiveFeature() {
            var feature = new FeatureState(MerchantFeature.COLLECTION, "ACTIVE", false, false);
            assertThat(MerchantStatusCalculator.stage("ACTIVE", 3, List.of(feature))).isEqualTo(Stage.CONFIGURING);
        }

        @Test
        @DisplayName("ACTIVE KYB, no features configured yet -> CONFIGURING (no stage is named for this gap in the spec)")
        void configuringWhenActiveWithNoFeaturesYet() {
            assertThat(MerchantStatusCalculator.stage("ACTIVE", 3, NO_FEATURES)).isEqualTo(Stage.CONFIGURING);
        }

        @Test
        @DisplayName("ACTIVE KYB, a feature is ACTIVE, synced and live in its service -> LIVE")
        void liveWhenAFeatureIsLiveInItsService() {
            var feature = new FeatureState(MerchantFeature.COLLECTION, "ACTIVE", true, true);
            assertThat(MerchantStatusCalculator.stage("ACTIVE", 3, List.of(feature))).isEqualTo(Stage.LIVE);
        }

        @Test
        @DisplayName("ACTIVE and synced but not yet live in its service -> CONFIGURING, not LIVE")
        void notLiveUntilTheOwningServiceConfirmsIt() {
            var feature = new FeatureState(MerchantFeature.COLLECTION, "ACTIVE", true, false);
            assertThat(MerchantStatusCalculator.stage("ACTIVE", 3, List.of(feature))).isEqualTo(Stage.CONFIGURING);
        }

        @Test
        @DisplayName("a suspended feature alongside a live one still reads LIVE")
        void liveIfAnyFeatureIsLiveEvenWithAnotherSuspended() {
            var live = new FeatureState(MerchantFeature.COLLECTION, "ACTIVE", true, true);
            var suspended = new FeatureState(MerchantFeature.PAYOUT, "SUSPENDED", true, false);
            assertThat(MerchantStatusCalculator.stage("ACTIVE", 3, List.of(live, suspended))).isEqualTo(Stage.LIVE);
        }

        @Test
        @DisplayName("REJECTED KYB with no features -> CONFIGURING, the same as no named stage exists for it either")
        void rejectedFallsBackToConfiguring() {
            assertThat(MerchantStatusCalculator.stage("REJECTED", 3, NO_FEATURES)).isEqualTo(Stage.CONFIGURING);
        }
    }

    @Nested
    @DisplayName("effective_status")
    class EffectiveStatusTest {

        @Test
        @DisplayName("a newly captured organisation with database status PENDING reads KYB_PENDING")
        void capturedOrganisationIsKybPending() {
            assertThat(MerchantStatusCalculator.effectiveStatus(false, "PENDING", "PENDING", NO_FEATURES))
                    .isEqualTo(EffectiveStatus.KYB_PENDING);
        }

        @Test
        @DisplayName("a deleted row is always CLOSED, regardless of every other field")
        void closedWhenDeleted() {
            var feature = new FeatureState(MerchantFeature.COLLECTION, "ACTIVE", true, true);
            assertThat(MerchantStatusCalculator.effectiveStatus(true, "ACTIVE", "ACTIVE", List.of(feature))).isEqualTo(EffectiveStatus.CLOSED);
        }

        @Test
        @DisplayName("organisation.status passes through directly when it isn't ACTIVE")
        void organisationStatusPassesThroughWhenNotActive() {
            assertThat(MerchantStatusCalculator.effectiveStatus(false, "SUSPENDED", "ACTIVE", NO_FEATURES)).isEqualTo(EffectiveStatus.SUSPENDED);
            assertThat(MerchantStatusCalculator.effectiveStatus(false, "CLOSED", "ACTIVE", NO_FEATURES)).isEqualTo(EffectiveStatus.CLOSED);
        }

        @Test
        @DisplayName("an ACTIVE organisation whose KYB isn't ACTIVE -> KYB_PENDING")
        void kybPendingWhenOrganisationActiveButKybIsNot() {
            assertThat(MerchantStatusCalculator.effectiveStatus(false, "ACTIVE", "PENDING", NO_FEATURES)).isEqualTo(EffectiveStatus.KYB_PENDING);
            assertThat(MerchantStatusCalculator.effectiveStatus(false, "ACTIVE", "REJECTED", NO_FEATURES)).isEqualTo(EffectiveStatus.KYB_PENDING);
        }

        @Test
        @DisplayName("KYB ACTIVE with no features configured yet is ACTIVE, not SUSPENDED (empty set is not \"every feature suspended\")")
        void activeWhenNoFeaturesExistYet() {
            assertThat(MerchantStatusCalculator.effectiveStatus(false, "ACTIVE", "ACTIVE", NO_FEATURES)).isEqualTo(EffectiveStatus.ACTIVE);
        }

        @Test
        @DisplayName("every existing feature suspended -> SUSPENDED")
        void suspendedWhenEveryFeatureIsSuspended() {
            var feature = new FeatureState(MerchantFeature.COLLECTION, "SUSPENDED", true, false);
            assertThat(MerchantStatusCalculator.effectiveStatus(false, "ACTIVE", "ACTIVE", List.of(feature))).isEqualTo(EffectiveStatus.SUSPENDED);
        }

        @Test
        @DisplayName("at least one feature not suspended -> ACTIVE")
        void activeWhenAtLeastOneFeatureIsNotSuspended() {
            var suspended = new FeatureState(MerchantFeature.PAYOUT, "SUSPENDED", true, false);
            var active = new FeatureState(MerchantFeature.COLLECTION, "ACTIVE", true, true);
            assertThat(MerchantStatusCalculator.effectiveStatus(false, "ACTIVE", "ACTIVE", List.of(suspended, active))).isEqualTo(EffectiveStatus.ACTIVE);
        }
    }
}
