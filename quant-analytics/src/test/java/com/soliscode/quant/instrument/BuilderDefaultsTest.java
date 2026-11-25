/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.termstructure.YieldTermStructure;
import com.soliscode.quant.option.OptionConventions;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    @DisplayName("a zero coupon bond built without a market takes the default bond market's option convention, "
        + "ALL_OPTIMAL")
    void testZeroCouponBondWithoutOptionConvention() {
        // Since #74 the option convention is the market's, not the bond's (F-001 requirements R-07).
        ZeroCouponBond bond = new ZeroCouponBond.BuilderBase()
            .setFirstSettleDate(SETTLE)
            .setMaturityDate(MATURITY)
            .setOfferingYield(0.04)
            .build();

        assertEquals(Markets.DEFAULT_BOND_MARKET.getDefaultOptionConvention(), bond.getOptionConvention());
        assertEquals(OptionConventions.ALL_OPTIMAL, bond.getOptionConvention());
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
