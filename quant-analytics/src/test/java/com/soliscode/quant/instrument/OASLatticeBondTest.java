/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.pricing.MeasureException;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.TestEngines;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// A bond's OAS lattice is rooted at the quote's settlement date (F-007 requirements R-10 and R-11).
///
/// The bond: 5% semiannual coupons on 100 from 15 January 2025 to 15 January 2028, on the 30/360 day count of ISDA
/// 2006 section 4.16(f), each 100 × ((1 + 0.05/2) − 1) = 2.5 on the default market's compounded coupon. Quoted on
/// Friday 13 March 2026, it settles one business day later, on Monday 16 March, after its first two coupons. The
/// curve is flat at 6%, compounded semiannually on the same day count and based at settlement, so at zero volatility
/// the lattice discounts a cash flow d days (30/360) away by 1.03^(−2d/360). The buyer receives 2.5 at 119, 299 and
/// 479 days and 102.5 at 659: 2.5 × (1.03^(−238/360) + 1.03^(−598/360) + 1.03^(−958/360)) + 102.5 ×
/// 1.03^(−1318/360) = 99.12948879831711951376472360663471870152, worked outside the code in Python's `decimal` to
/// 40 digits. The tolerance, 1e-10 per 100, covers the rounding of a few powers and of the coupon's compounding.
@DisplayName("A bond's OAS lattice is rooted at the quote's settlement date")
class OASLatticeBondTest {

    private static final double TOLERANCE = 1e-10;

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final LocalDate TRADE = LocalDate.of(2026, 3, 13);
    private static final LocalDate SETTLE = LocalDate.of(2026, 3, 16);

    private static FixedCouponBond bond() {
        return FixedCouponBond.builder()
                .setMarket(Markets.DEFAULT_BOND_MARKET.withBasis(BASIS))
                .setBasis(BASIS)
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2028, 1, 15))
                .setAnnualRate(0.05)
                .build();
    }

    private static ZeroRateCurve flat(final LocalDate base) {
        return new ZeroRateCurve.Builder().setBaseDate(base).setBasis(BASIS).addPoint(0.25, 0.06)
                .addPoint(30.0, 0.06).build();
    }

    private static Scenario scenario(final FixedCouponBond bond) {
        return Scenario.empty()
                .overrideFactor(bond.getMarket().getDiscountCurveSymbol(), flat(SETTLE))
                .overrideFactor(bond.getMarket().getVolatilitySymbol(), new ConstantFactorPath<>(0.0));
    }

    @Test
    @DisplayName("settled after its first coupons, the bond's OAS present value is the buyer's cash flows'")
    void presentValueFromSettlement() {
        final FixedCouponBond bond = bond();
        final OASQuote quote = Quote.ofOAS(0.0, TRADE, bond.getMarket());
        assertEquals(SETTLE, quote.getSettleDate());
        // The bond has no option, so it is valued on the lattice under Scope.ALL, as its OAS methods did until #74
        // (F-001 design section 11).
        assertEquals(99.12948879831711951376472360663471870152, TestEngines.value(TestEngines.onLattice(bond,
                scenario(bond)), bond, quote, Measures.PRESENT_VALUE), TOLERANCE);
    }

    @Test
    @DisplayName("a lattice held in the scenario that starts before the settlement date is refused")
    void scenarioLatticeRefused() {
        final FixedCouponBond bond = bond();
        final RateLattice early = new RateLattice(bond.getCashflows().getCashflowDates(),
                flat(LocalDate.of(2025, 7, 15)), new ConstantFactorPath<>(0.0));
        final Scenario scenario = scenario(bond).overrideFactor(bond.getMarket().getDiscountLatticeSymbol(), early);
        // The engine reports the refusal as a MeasureException with it as its cause (F-001 requirements R-31).
        final MeasureException e = assertThrows(MeasureException.class,
                () -> TestEngines.value(TestEngines.onLattice(bond, scenario), bond,
                        Quote.ofOAS(0.0, TRADE, bond.getMarket()), Measures.PRESENT_VALUE));
        final IllegalArgumentException cause = assertInstanceOf(IllegalArgumentException.class, e.getCause());
        assertTrue(cause.getMessage().startsWith("lattice:"), cause.getMessage());
    }
}
