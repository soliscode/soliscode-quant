/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.instrument.spec;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;

import static org.assertj.core.api.Assertions.assertThat;

/// `setDefaultsFromMarket` is one method, overridden at each level of the specifications, so a call through a base
/// type sets every default the specification has (#20: each level overloaded the one above with its own builder
/// type, so a call through `BondSpec` or `InstrumentSpec` skipped the defaults of the levels below).
@DisplayName("Test for BondSpec")
class BondSpecTest {

    /// A specification that sets no defaults of its own, so that a builder starts empty.
    private static final class NoDefaultsSpec extends FixedCouponBondSpec {
        @Override
        public void setDefaults(final FixedCouponBond.Builder builder) {
            // Nothing: the test sets the defaults itself.
        }
    }

    @Test
    @DisplayName("a call through BondSpec sets the coupon and fixed coupon defaults")
    void callThroughBondSpecSetsEveryDefault() {
        final NoDefaultsSpec spec = new NoDefaultsSpec();
        final FixedCouponBond.Builder builder = new FixedCouponBond.Builder(spec);
        final BondMarket market = Markets.defaultBondMarket();
        final BondSpec<FixedCouponBond.Builder, FixedCouponBond> base = spec;

        base.setDefaultsFromMarket(builder, market);

        assertEveryDefault(builder, market);
    }

    @Test
    @DisplayName("a call through InstrumentSpec sets the bond, coupon and fixed coupon defaults")
    void callThroughInstrumentSpecSetsEveryDefault() {
        final NoDefaultsSpec spec = new NoDefaultsSpec();
        final FixedCouponBond.Builder builder = new FixedCouponBond.Builder(spec);
        final BondMarket market = Markets.defaultBondMarket();
        final InstrumentSpec<FixedCouponBond.Builder, BondMarket, FixedCouponBond> base = spec;

        base.setDefaultsFromMarket(builder, market);

        assertEveryDefault(builder, market);
    }

    private static void assertEveryDefault(final FixedCouponBond.Builder builder, final BondMarket market) {
        // InstrumentSpec's
        assertThat(builder.getMarket()).contains(market);
        assertThat(builder.getHolidayCalendar()).contains(market.getDefaultCalendar());
        // BondSpec's
        assertThat(builder.getOriginalNotional()).contains(BondSpec.DEFAULT_ORIGINAL_NOTIONAL);
        assertThat(builder.getPriceConvention()).contains(market.getDefaultPriceConvention());
        // CouponBondSpec's
        assertThat(builder.getRollConvention()).contains(market.getDefaultRollConvention());
        assertThat(builder.getCouponFrequency()).contains(market.getDefaultCouponRateBasis().getFrequency());
        // FixedCouponBondSpec's
        assertThat(builder.getOptionConvention()).contains(market.getDefaultOptionConvention());
    }
}
