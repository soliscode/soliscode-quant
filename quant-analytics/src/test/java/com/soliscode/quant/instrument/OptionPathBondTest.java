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
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.BondAnalysis;
import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowOASCalculations;
import com.soliscode.quant.calc.OASAnalysis;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.calc.ZSpreadAnalysis;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.style.BermudanOptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// A bond with embedded options takes the option path through `Bond`'s generic analytics (#52): `presentValue` and
/// each quote switch that reads `hasOptions()` values it on the OAS rate lattice, and a bond without options on its
/// curve. Until #52 `hasOptions()` was false for every bond, so every bond went through them as a z-spread.
///
/// The bond is F. J. Fabozzi's callable bond of [com.soliscode.quant.calc.OASLatticeCallableTest]: 6.5% annual
/// coupons on 100 from 15 January 2026 to 15 January 2030, on the 30/360 day count of ISDA 2006 section 4.16(f),
/// each 100 × ((1 + 0.065) − 1) = 6.5 on the market's compounded coupon, callable at 100 at the end of years 1, 2 and
/// 3. The curve is the zeros bootstrapped there from par yields of 3.5%, 4.2%, 4.7% and 5.2%, and the volatility is
/// 10%. The values on that tree are Fabozzi's 102.899 at a zero OAS (confirmed by P. Stutz, "CFA Level II Fixed
/// Income Review", CFA Society Los Angeles, October 2024, slide 24), worked by hand in Python's `decimal` to 40
/// digits as 102.8985507246376811594202898550724637681, and 102.2180086347205845684009495187996064501 at 35 bp, worked
/// by hand on the same tree. Traded on Wednesday 14 January 2026, the bond settles one business day later, on its
/// issue date, with no accrued interest, so its present value and its price on 100 agree.
///
/// At a zero OAS the bond is called at year 1 in every state of the tree, so it is worth 106.5 / 1.035 on the lattice
/// and on the curve alike, and its present value cannot tell the two paths apart. The present value is therefore also
/// checked on the same bond callable at years 2 and 3 only: 103.8645459034115277948670177303720875729, worked by hand
/// in Python's `decimal` to 60 digits on a tree calibrated independently of the code (bisection on each level's central
/// rate, rates e^(±0.1) apart, against the bootstrapped discount factors), which reproduces Fabozzi's tree to its
/// printed four decimals, 104.643 option-free and 102.899 callable, and the 35 bp figure above.
///
/// Where an entry point solves from the price (a yield, a z-spread or an OAS from a price), the figure it is checked
/// against is the solve from the hand price, through the method named for it.
///
/// Tolerances: 1e-8 per 100 against the hand figures, which the calibration's accuracy allows (F-007 design section
/// 7). A yield, z-spread or OAS solved from the price the bond gives is checked against one solved from the hand
/// price to its solver's accuracy, 1e-5 (the yield solver's for a yield, the spread solver's for a spread): each solve
/// lands within that accuracy of the root for its own price, and the two prices differ by at most 1e-8 per 100, which
/// moves the root by about 1e-8 / (price × duration), some 4e-11.
@DisplayName("A bond with embedded options takes the option path through the generic analytics")
class OptionPathBondTest {

    private static final double HAND_TOLERANCE = 1e-8;
    private static final double SOLVED_TOLERANCE = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy();
    private static final double YIELD_TOLERANCE = BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG.getAccuracy();

    private static final InterestRateBasis ANNUAL = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.ANNUAL);
    private static final BondMarket MARKET = Markets.DEFAULT_BOND_MARKET.withBasis(ANNUAL);

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 14);
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);

    /// The zeros bootstrapped from the par yields ([com.soliscode.quant.calc.OASLatticeCallableTest]).
    private static final double[] ZEROS = {0.035, 0.04214802573956358794, 0.04735244719241049100,
        0.05270595397335355336};

    private static final double VOLATILITY = 0.10;
    private static final double OAS = 0.0035;

    /// Callable at 100 at the end of years 1 to 3, at a zero OAS (Fabozzi: 102.899).
    private static final double CALLABLE = 102.8985507246376811594202898550724637681;
    /// At an OAS of 35 bp.
    private static final double CALLABLE_AT_35 = 102.2180086347205845684009495187996064501;
    /// Callable at 100 at the end of years 2 and 3 only, at a zero OAS.
    private static final double CALLABLE_FROM_YEAR_TWO = 103.8645459034115277948670177303720875729;

    private static LocalDate year(final int n) {
        return SETTLE.plusYears(n);
    }

    private static EmbeddedOption callAtPar() {
        return new EmbeddedFullCallOption(100.0, new BermudanOptionStyle(List.of(year(1), year(2), year(3)), 0),
                false);
    }

    private static FixedCouponBond.Builder builder() {
        return FixedCouponBond.builder()
                .setMarket(MARKET)
                .setBasis(ANNUAL)
                .setFirstSettleDate(SETTLE)
                .setMaturityDate(year(4))
                .setAnnualRate(0.065);
    }

    private static FixedCouponBond callable() {
        return builder().addOption(callAtPar()).build();
    }

    private static ZeroRateCurve curve() {
        final ZeroRateCurve.Builder builder = new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(ANNUAL);
        for (int n = 1; n <= 4; n++) {
            builder.addPoint(n, ZEROS[n - 1]);
        }
        return builder.build();
    }

    private static Scenario scenario() {
        return Scenario.empty()
                .overrideFactor(MARKET.getDiscountCurveSymbol(), curve())
                .overrideFactor(MARKET.getVolatilitySymbol(), new ConstantFactorPath<>(VOLATILITY));
    }

    private static OASQuote oasQuote() {
        final OASQuote quote = Quote.ofOAS(OAS, TRADE, MARKET);
        assertEquals(SETTLE, quote.getSettleDate());
        return quote;
    }

    private static PriceQuote handPrice() {
        return new PriceQuote(CALLABLE_AT_35, TRADE, SETTLE, MARKET);
    }

    @Test
    @DisplayName("a bond with embedded options has options, and one without them has none, for every bond type")
    void hasOptions() {
        assertTrue(callable().hasOptions());
        assertFalse(builder().build().hasOptions());
        assertTrue(new ZeroCouponBond.BuilderBase().setFirstSettleDate(SETTLE).setMaturityDate(year(4))
                .setOfferingYield(0.04).addOption(callAtPar()).build().hasOptions());
        assertFalse(new ZeroCouponBond.BuilderBase().setFirstSettleDate(SETTLE).setMaturityDate(year(4))
                .setOfferingYield(0.04).build().hasOptions());
        // An interest-at-maturity bond takes no options.
        assertFalse(InterestAtMaturityBond.newBuilder().setMarket(MARKET).setFirstSettleDate(SETTLE)
                .setMaturityDate(year(4)).setAnnualRate(0.04).setOfferingYield(0.04).build().hasOptions());
    }

    @Test
    @DisplayName("a callable bond's present value is its value on the lattice at a zero OAS")
    void presentValue() {
        assertEquals(CALLABLE, callable().presentValue(TRADE, scenario()), HAND_TOLERANCE);
        final FixedCouponBond fromYearTwo = builder()
                .addOption(new EmbeddedFullCallOption(100.0, new BermudanOptionStyle(List.of(year(2), year(3)), 0),
                        false))
                .build();
        assertEquals(CALLABLE_FROM_YEAR_TWO, fromYearTwo.presentValue(TRADE, scenario()), HAND_TOLERANCE);
    }

    @Test
    @DisplayName("an OAS quote's present value, price and price analysis are the callable bond's on the lattice")
    void presentValueAndPriceFromQuote() {
        final FixedCouponBond bond = callable();
        final Scenario scenario = scenario();
        assertEquals(CALLABLE_AT_35, bond.presentValueFromQuote(oasQuote(), scenario), HAND_TOLERANCE);
        assertEquals(CALLABLE_AT_35, bond.priceFromQuote(oasQuote(), scenario), HAND_TOLERANCE);

        final BondAnalysis analysis = bond.priceAnalysisFromQuote(oasQuote(), scenario);
        assertInstanceOf(OASAnalysis.class, analysis);
        assertEquals(CALLABLE_AT_35, analysis.getPrice(), HAND_TOLERANCE);
    }

    @Test
    @DisplayName("an OAS quote's yield and yield analysis are those of the callable bond's price on the lattice")
    void yieldFromQuote() {
        final FixedCouponBond bond = callable();
        final Scenario scenario = scenario();
        final double yield = bond.yieldFromPrice(handPrice(), scenario);
        assertEquals(yield, bond.yieldFromQuote(oasQuote(), scenario), YIELD_TOLERANCE);

        final YieldAnalysis analysis = bond.yieldAnalysisFromQuote(oasQuote(), scenario);
        assertEquals(CALLABLE_AT_35, analysis.getPrice(), HAND_TOLERANCE);
        assertEquals(yield, analysis.getYield(), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("an OAS quote's z-spread and z-spread analysis are those of the callable bond's price on the lattice")
    void zSpreadFromQuote() {
        final FixedCouponBond bond = callable();
        final Scenario scenario = scenario();
        final double zSpread = bond.zSpreadFromPrice(handPrice(), scenario);
        assertEquals(zSpread, bond.zSpreadFromQuote(oasQuote(), scenario), SOLVED_TOLERANCE);

        final ZSpreadAnalysis analysis = bond.zSpreadAnalysisFromQuote(oasQuote(), scenario);
        assertEquals(CALLABLE_AT_35, analysis.getPrice(), HAND_TOLERANCE);
        assertEquals(zSpread, analysis.getSpread(), SOLVED_TOLERANCE);
    }

    @Test
    @DisplayName("a z-spread quote's OAS is solved on the lattice from the price the z-spread gives")
    void oasFromZSpreadQuote() {
        final FixedCouponBond bond = callable();
        final Scenario scenario = scenario();
        final double zSpread = bond.zSpreadFromPrice(handPrice(), scenario);
        final ZSpreadQuote quote = Quote.ofZSpread(zSpread, TRADE, MARKET);
        final double price = bond.priceFromZSpread(quote, scenario);
        final double expected = CashflowOASCalculations.oasFromPrice(bond.getCashflows(), TRADE, SETTLE, price,
                curve(), new ConstantFactorPath<>(VOLATILITY), bond.getOptions(), bond.getOptionConvention(),
                scenario, bond.getPriceConvention(), BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);

        assertEquals(expected, bond.oasFromQuote(quote, scenario), SOLVED_TOLERANCE);
    }

    @Test
    @DisplayName("an OAS quote's OAS analysis is the callable bond's on the lattice, at the quoted OAS")
    void oasAnalysisFromQuote() {
        final FixedCouponBond bond = callable();
        final OASAnalysis analysis = bond.oasAnalysisFromQuote(oasQuote(), scenario());
        // The analysis solves the OAS back from the quote's price and reprices at the OAS solved, so its price is
        // the hand figure to the OAS solver's accuracy on the residual, 1e-6 per 100 (F-001 design section 12.4).
        assertEquals(CALLABLE_AT_35, analysis.getPrice(),
                BondCalculations.DEFAULT_OAS_SOLVER_CONFIG.getFunctionAccuracy());
        assertEquals(OAS, analysis.getOas(), SOLVED_TOLERANCE);
    }
}
