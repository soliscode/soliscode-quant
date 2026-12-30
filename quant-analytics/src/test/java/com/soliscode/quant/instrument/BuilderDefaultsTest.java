/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.termstructure.YieldTermStructure;
import com.soliscode.quant.option.OptionConventions;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// What is built where the market was not set (#5): the default bond market's conventions, and no
/// `NullPointerException`.
@DisplayName("Test for the unset market of builders")
class BuilderDefaultsTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2031, 1, 15);

    @Test
    @DisplayName("a zero coupon bond built without a market takes the default bond market's option convention, "
        + "ALL_OPTIMAL")
    void testZeroCouponBondWithoutOptionConvention() {
        // Since #74 the option convention is the market's, not the bond's (F-001 requirements R-07).
        Bond bond = Bond.builder()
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
