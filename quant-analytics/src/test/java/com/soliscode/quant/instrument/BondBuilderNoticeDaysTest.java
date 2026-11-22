/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.catalog.Markets;

import static org.assertj.core.api.Assertions.assertThat;

/// A bond's builder is the [com.soliscode.quant.option.OptionHostBuilder] its options are built into (#78). Its
/// default call notice days are its market's, or the default bond market's when no market is set: `DefaultBondMarket`
/// states 0 days, and the market here is given 7.
@DisplayName("Tests for a bond builder's default call notice days")
class BondBuilderNoticeDaysTest {

    /// A specification that sets no defaults, so that the builder has no market.
    private static final class NoDefaultsSpec extends FixedCouponBondSpec {
        @Override
        public void setDefaults(final FixedCouponBond.Builder builder) {
            // Nothing: the builder starts with no market.
        }
    }

    @Test
    @DisplayName("A bond builder with a market gives that market's call notice days")
    void builderGivesItsMarketsNoticeDays() {
        FixedCouponBond.Builder builder = FixedCouponBond.builder()
            .setMarket(Markets.defaultBondMarket().withCallNoticeDays(7));

        assertThat(builder.getDefaultCallNoticeDays()).isEqualTo(7);
    }

    @Test
    @DisplayName("A bond builder with no market gives the default bond market's call notice days")
    void builderWithNoMarketGivesTheDefaultBondMarketsNoticeDays() {
        FixedCouponBond.Builder builder = new FixedCouponBond.Builder(new NoDefaultsSpec());

        assertThat(builder.getMarket()).isEmpty();
        assertThat(builder.getDefaultCallNoticeDays()).isZero();
    }
}
