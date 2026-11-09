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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.OASAnalysis;
import com.soliscode.quant.calc.ZSpreadAnalysis;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.termstructure.YieldTermStructure;
import com.soliscode.quant.rate.InterestRateBases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The OAS analysis of a bond with no embedded options, which needs no rate volatility.
///
/// With no options, the OAS is the z-spread: the analysis prices the bond from the quoted spread, then solves for the
/// spread from that price, so it must return the spread quoted. Until #8 it did not (#21): the spread solver's
/// Newton step set each new estimate as a bound by the sign of the point before it, and its bisection step evaluated
/// the function at the lower bound instead of the midpoint, so the bracket crossed and the solver returned a point
/// that was not a root (-0.00136 for a spread of 0.001).
@DisplayName("Tests for the OAS analysis of a bond with no options")
public class OptionFreeOASAnalysisTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2031, 1, 15);

    /// The trade date of the quotes, and the settle date a quote on it gets: one business day later, a Friday.
    private static final LocalDate QUOTE_SETTLE = LocalDate.of(2026, 1, 16);

    /// The spread solver's absolute accuracy (`BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG`, 0.00001): the spread
    /// found again is within this of the spread quoted.
    private static final double SPREAD_TOLERANCE = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy();

    /// A price from a given spread is compared to the hand calculation to within rounding, far tighter than a price
    /// is quoted.
    private static final double PRICE_TOLERANCE = 1e-9;

    /// The analysis reprices the bond at the spread the solver found, not the spread quoted, so its price is compared
    /// more loosely: a millionth of a point per 100, still far below a quoted price's precision. The solver's
    /// accuracy alone would allow more (1e-5 of spread is about 4e-3 of price here, at a price sensitivity of about
    /// 400 per unit of spread); 1e-6 holds because its Newton steps converge far past that accuracy (the observed
    /// price error is about 1e-8). A solver change that stops nearer its accuracy fails here, and should be looked at.
    private static final double SOLVED_PRICE_TOLERANCE = 1e-6;

    private static final double ZERO_RATE = 0.04;

    /// The years from [#QUOTE_SETTLE] to [#MATURITY] by Actual/Actual (ISDA), the day count of
    /// `InterestRateBases.DEFAULT` (ISDA 2006 Definitions, section 4.16(b)): the days in each calendar year over that
    /// year's length. 350 days of 2026 (16 January to 1 January 2027), the four whole years 2027 to 2030, and 14 days
    /// of 2031 (1 January to 15 January). 2026 and 2031 are not leap years, and each whole year (the leap year 2028
    /// among them) counts as one: 350/365 + 4 + 14/365 = 4 + 364/365.
    private static final double YEARS_TO_MATURITY = 4.0 + 364.0 / 365.0;

    private static ZeroCouponBond bond() {
        return new ZeroCouponBond.BuilderBase()
                .setFirstSettleDate(SETTLE)
                .setMaturityDate(MATURITY)
                .setOfferingYield(0.04)
                .build();
    }

    /// A flat zero curve at [#ZERO_RATE], semiannual, Actual/Actual (ISDA), based at the quotes' settle date, so the
    /// discount factor to maturity is the textbook one: the curve is built from its rates, not bootstrapped.
    private static ZeroRateCurve flatCurve() {
        return new ZeroRateCurve.Builder()
                .setBaseDate(QUOTE_SETTLE)
                .setBasis(InterestRateBases.DEFAULT)
                .addPoint(0.5, ZERO_RATE)
                .addPoint(10.0, ZERO_RATE)
                .build();
    }

    private static Scenario scenarioWith(final ZeroCouponBond bond, final ZeroRateCurve curve) {
        return Scenario.empty().overrideFactor(bond.getMarket().getDiscountCurveSymbol(), curve);
    }

    /// The clean price per 100 of a zero coupon bond priced at the zero rate plus the spread, compounded semiannually:
    /// \\( 100 / (1 + (r + s)/2)^{2t} \\) (J. C. Hull, *Options, Futures, and Other Derivatives*, 10th edition,
    /// section 4.2). A zero coupon bond accrues no coupon interest, so the clean price is the present value.
    private static double handPrice(final double spread) {
        return 100.0 / Math.pow(1.0 + (ZERO_RATE + spread) / 2.0, 2.0 * YEARS_TO_MATURITY);
    }

    /// With no options, the OAS analysis is the z-spread analysis, and a scenario that holds only the discount curve
    /// is enough: the analysis carries no volatility. #5 keeps this working (a missing volatility is not refused here).
    /// It is #21's reproduction too, so it asserts the spread round trip as well.
    @Test
    @DisplayName("an option-free bond's OAS analysis needs no volatility in the scenario, and returns the OAS quoted")
    public void testOASAnalysisWithoutVolatility() {
        final ZeroCouponBond bond = bond();
        final ZeroRateCurve curve = new YieldTermStructure.Builder()
                .setBaseDate(SETTLE)
                .addFixedCouponTerm(MATURITY, 0.04, Quote.ofYield(0.04))
                .build()
                .getZeroRateCurve(Scenario.empty());
        final Scenario scenario = scenarioWith(bond, curve);

        assertThat(scenario.hasFactor(bond.getMarket().getVolatilitySymbol())).isFalse();

        final OASAnalysis analysis = bond.oasAnalysisFromQuote(Quote.ofOAS(0.001, SETTLE, bond.getMarket()), scenario);

        assertThat(analysis.getVolatility()).isNull();
        assertThat(analysis.getOas()).isCloseTo(0.001, within(SPREAD_TOLERANCE));
    }

    /// The OAS analysis of an OAS quote prices the bond at the hand-calculated price and returns the spread quoted.
    /// The spreads span negative, zero, small and large.
    @ParameterizedTest(name = "OAS {0}")
    @ValueSource(doubles = {-0.005, 0.0, 0.001, 0.01, 0.05})
    @DisplayName("the OAS analysis of an OAS quote returns the spread quoted, at the hand-calculated price")
    public void testOASAnalysisRoundTrip(final double spread) {
        final ZeroCouponBond bond = bond();
        final Scenario scenario = scenarioWith(bond, flatCurve());
        final OASQuote quote = Quote.ofOAS(spread, SETTLE, bond.getMarket());

        assertThat(quote.getSettleDate()).isEqualTo(QUOTE_SETTLE);

        final OASAnalysis analysis = bond.oasAnalysisFromQuote(quote, scenario);

        assertThat(analysis.getPrice()).isCloseTo(handPrice(spread), within(SOLVED_PRICE_TOLERANCE));
        assertThat(analysis.getOas()).isCloseTo(spread, within(SPREAD_TOLERANCE));
    }

    /// The two steps of the option-free OAS analysis, each against the hand calculation: the price from a z-spread is
    /// the hand-calculated price, and the z-spread from that price is the spread it was calculated at. (The OAS from
    /// a price goes through the rate lattice and needs a volatility, even with no options: that is #24's.)
    @ParameterizedTest(name = "z-spread {0}")
    @ValueSource(doubles = {-0.005, 0.0, 0.001, 0.01, 0.05})
    @DisplayName("the price from a z-spread and the z-spread from that price agree with the hand calculation")
    public void testZSpreadPriceRoundTrip(final double spread) {
        final ZeroCouponBond bond = bond();
        final Scenario scenario = scenarioWith(bond, flatCurve());

        final double price = bond.priceFromZSpread(Quote.ofZSpread(spread, SETTLE, bond.getMarket()), scenario);
        final ZSpreadAnalysis analysis = bond.zSpreadAnalysisFromQuote(
                Quote.ofPrice(handPrice(spread), SETTLE, bond.getMarket()), scenario);

        assertThat(price).isCloseTo(handPrice(spread), within(PRICE_TOLERANCE));
        assertThat(analysis.getSpread()).isCloseTo(spread, within(SPREAD_TOLERANCE));
    }
}
