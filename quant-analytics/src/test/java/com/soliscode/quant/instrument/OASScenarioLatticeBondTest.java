/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowOASCalculations;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.TestEngines;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/// A bond's OAS from a price is solved on the lattice its price from an OAS uses: the one the scenario holds under
/// the market's discount-lattice symbol, when it holds one (#55, F-007 requirements R-11). Since #74 these are the
/// engine's measures on the lattice for every bond, `LatticeModel.bdt(Scope.ALL)` (F-001 design section 11).
///
/// The bond is [OASLatticeBondTest]'s: 5% semiannual coupons on 100 from 15 January 2025 to 15 January 2028, on the
/// 30/360 day count of ISDA 2006 section 4.16(f), quoted on Friday 13 March 2026 and settled on Monday 16 March. The
/// scenario's curve is flat at 6%, but the lattice it holds is calibrated to a curve flat at 4%, at zero volatility,
/// so a lattice built from the scenario's curve would value the bond some 3.5 per 100 lower. On the 4% lattice the
/// buyer's cash flows, 2.5 at 119, 299 and 479 days (30/360) and 102.5 at 659, are worth 2.5 × (1.02^(−238/360) +
/// 1.02^(−598/360) + 1.02^(−958/360)) + 102.5 × 1.02^(−1318/360) = 102.5900298258584520682823048295534116300 at a
/// zero OAS, worked outside the code in Python's `decimal` to 50 digits.
///
/// The OAS is solved to the default solver's accuracy, 1e-5 ([BondCalculations#DEFAULT_SPREAD_SOLVER_CONFIG]). A
/// price moves with the OAS by at most the time-weighted cash flows, under 1.84 years × 110 ≈ 200 per unit of OAS, so
/// a price from a solved OAS is within 2e-3 per 100 of the price solved from.
@DisplayName("A bond's OAS from a price is solved on the scenario's lattice")
class OASScenarioLatticeBondTest {

    private static final double OAS_TOLERANCE = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy();
    private static final double PRICE_TOLERANCE = 2e-3;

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

    private static ZeroRateCurve flat(final double rate) {
        return new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(BASIS).addPoint(0.25, rate)
                .addPoint(30.0, rate).build();
    }

    /// The lattice the scenario holds: rooted at settlement, on the curve flat at 4%.
    private static RateLattice lattice(final FixedCouponBond bond) {
        return CashflowOASCalculations.lattice(bond.getCashflows(), TRADE, SETTLE, bond.getOptions(),
                bond.getOptionConvention(), Scenario.empty(), flat(0.04), new ConstantFactorPath<>(0.0));
    }

    /// A curve flat at 6% and zero volatility, beside a lattice on another curve.
    private static Scenario scenario(final FixedCouponBond bond, final RateLattice lattice) {
        return Scenario.empty()
                .overrideFactor(bond.getMarket().getDiscountCurveSymbol(), flat(0.06))
                .overrideFactor(bond.getMarket().getVolatilitySymbol(), new ConstantFactorPath<>(0.0))
                .overrideFactor(bond.getMarket().getDiscountLatticeSymbol(), lattice);
    }

    /// A measure on the lattice, which the bond's methods named for an OAS valued every bond on (F-001 design section
    /// 11: `LatticeModel.bdt(Scope.ALL)`); this bond has no option.
    private static double onLattice(final FixedCouponBond bond, final Quote quote, final Scenario scenario,
            final Measure<Double> measure) {
        return TestEngines.value(TestEngines.onLattice(bond, scenario), bond, quote, measure);
    }

    @Test
    @DisplayName("a price gives back the same price through its OAS")
    void priceOASPriceRoundTrip() {
        final FixedCouponBond bond = bond();
        final Scenario scenario = scenario(bond, lattice(bond));
        final double oas = onLattice(bond, Quote.ofPrice(101.0, TRADE, bond.getMarket()), scenario, Measures.OAS);
        assertEquals(101.0, onLattice(bond, Quote.ofOAS(oas, TRADE, bond.getMarket()), scenario, Measures.PRICE),
                PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("an OAS gives back the same OAS through its price, solved alone or with its durations")
    void oasPriceOASRoundTrip() {
        final FixedCouponBond bond = bond();
        final Scenario scenario = scenario(bond, lattice(bond));
        final double price = onLattice(bond, Quote.ofOAS(0.01, TRADE, bond.getMarket()), scenario, Measures.PRICE);
        assertEquals(0.01, onLattice(bond, Quote.ofPrice(price, TRADE, bond.getMarket()), scenario, Measures.OAS),
                OAS_TOLERANCE);
        assertEquals(0.01, TestEngines.analyze(TestEngines.onLattice(bond, scenario), bond,
                Quote.ofPrice(price, TRADE, bond.getMarket()), Measures.OAS, Measures.OAS_DURATION)
                .getDouble(Measures.OAS), OAS_TOLERANCE);
    }

    @Test
    @DisplayName("the analysis of the price at a zero OAS is on the scenario's lattice, at the 4% present value")
    void analysisOnTheScenarioLattice() {
        final FixedCouponBond bond = bond();
        final RateLattice lattice = lattice(bond);
        final Scenario scenario = scenario(bond, lattice);
        final double price = onLattice(bond, Quote.ofOAS(0.0, TRADE, bond.getMarket()), scenario, Measures.PRICE);
        final Analysis analysis = TestEngines.analyze(TestEngines.onLattice(bond, scenario), bond,
                Quote.ofPrice(price, TRADE, bond.getMarket()), Measures.OAS, Measures.PRESENT_VALUE);
        assertEquals(0.0, analysis.getDouble(Measures.OAS), OAS_TOLERANCE);
        assertEquals(102.5900298258584520682823048295534116300, analysis.getDouble(Measures.PRESENT_VALUE),
                PRICE_TOLERANCE);
        // The analysis reports the scenario's curve, which its step read, though the OAS is on the held lattice's,
        // built at 4% (F-001 design section 20.3); the OAS analysis reported the lattice's.
        assertSame(scenario.requireFactor(bond.getMarket().getDiscountCurveSymbol()),
                analysis.getCurve().orElseThrow());
    }

    @Test
    @DisplayName("a scenario that holds only the lattice is enough to solve an OAS from a price")
    void latticeAlone() {
        final FixedCouponBond bond = bond();
        final Scenario scenario = Scenario.empty()
                .overrideFactor(bond.getMarket().getDiscountLatticeSymbol(), lattice(bond));
        final double price = onLattice(bond, Quote.ofOAS(0.01, TRADE, bond.getMarket()), scenario, Measures.PRICE);
        assertEquals(0.01, onLattice(bond, Quote.ofPrice(price, TRADE, bond.getMarket()), scenario, Measures.OAS),
                OAS_TOLERANCE);
    }
}
