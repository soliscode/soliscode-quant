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

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.spec.BondSpec;
import com.soliscode.quant.instrument.spec.InstrumentSpec;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.termstructure.YieldTermStructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Builders whose fields were left null by some constructors (#5): each now starts with every field unset
/// (an empty `Optional`), so that building falls back to the defaults instead of throwing
/// `NullPointerException`.
@DisplayName("Test for the unset fields of builders")
class BuilderDefaultsTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2031, 1, 15);

    /// A bond builder made through the specification constructor of `AbstractBond.Builder`, which no builder in the
    /// library uses.
    private static final class SpecBuilder extends AbstractBond.Builder<SpecBuilder, ZeroCouponBond> {

        SpecBuilder(final BondSpec<SpecBuilder, ZeroCouponBond> spec) {
            super(spec);
        }

        @Override
        public SpecBuilder self() {
            return this;
        }

        @Override
        public ZeroCouponBond build() {
            throw new UnsupportedOperationException();
        }
    }

    /// An instrument builder made through the specification constructor of `AbstractInstrument.Builder` itself,
    /// which no builder in the library uses.
    private static final class InstrumentSpecBuilder
            extends AbstractInstrument.Builder<InstrumentSpecBuilder, BondMarket, ZeroCouponBond> {

        InstrumentSpecBuilder(final InstrumentSpec<InstrumentSpecBuilder, BondMarket, ZeroCouponBond> spec) {
            super(spec);
        }

        @Override
        public InstrumentSpecBuilder self() {
            return this;
        }

        @Override
        public ZeroCouponBond build() {
            throw new UnsupportedOperationException();
        }
    }

    /// Before #5 this constructor left the market and calendar null, where the others leave them unset.
    @Test
    @DisplayName("an instrument builder made from a specification starts with its fields unset")
    void testInstrumentSpecConstructor() {
        InstrumentSpecBuilder builder = new InstrumentSpecBuilder(new InstrumentSpec<>() {
            @Override
            public void setDefaults(final InstrumentSpecBuilder b) {
            }

            @Override
            public ZeroCouponBond build(final InstrumentSpecBuilder b) {
                throw new UnsupportedOperationException();
            }
        });

        assertEquals(Optional.empty(), builder.getMarket());
        assertEquals(Optional.empty(), builder.getHolidayCalendar());
    }

    @Test
    @DisplayName("a bond builder made from a specification has the specification's values and no others")
    void testSpecConstructor() {
        SpecBuilder builder = new SpecBuilder(new BondSpec<>() {
            @Override
            public void setDefaults(final SpecBuilder b) {
                b.setMaturityDate(MATURITY);
            }

            @Override
            public ZeroCouponBond build(final SpecBuilder b) {
                throw new UnsupportedOperationException();
            }
        });

        assertEquals(Optional.of(MATURITY), builder.getMaturityDate());
        assertEquals(Optional.empty(), builder.getMarket());
        assertEquals(Optional.empty(), builder.getHolidayCalendar());
        assertEquals(Optional.empty(), builder.getFirstSettleDate());
        assertEquals(Optional.empty(), builder.getOfferingYield());
        assertEquals(Optional.empty(), builder.getPriceConvention());
    }

    @Test
    @DisplayName("a zero coupon bond built without an option convention takes ALL_OPTIMAL")
    void testZeroCouponBondWithoutOptionConvention() {
        ZeroCouponBond.BuilderBase builder = new ZeroCouponBond.BuilderBase()
            .setFirstSettleDate(SETTLE)
            .setMaturityDate(MATURITY)
            .setOfferingYield(0.04);

        assertTrue(builder.getOptionConvention().isEmpty());
        assertEquals(OptionConventions.ALL_OPTIMAL, builder.build().getOptionConvention());
    }

    @Test
    @DisplayName("a yield term structure built without a market takes the default bond market's yield basis")
    void testYieldTermStructureWithoutMarket() {
        YieldTermStructure structure = new YieldTermStructure.Builder()
            .setBaseDate(SETTLE)
            .addFixedCouponTerm(MATURITY, 0.04, Quote.ofYield(0.04, SETTLE))
            .build();

        assertEquals(Markets.DEFAULT_BOND_MARKET.getDefaultYieldBasis(), structure.getBasis());
    }
}
