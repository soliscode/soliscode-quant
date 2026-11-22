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

package com.soliscode.quant.calc;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverFailures;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.model.curve.DiscreteCurve;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.termstructure.YieldTermStructure;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// The bootstrap of a zero curve from par bonds, against the closed-form discount factors.
///
/// A par bond's price is 100 at a yield equal to its coupon, on a coupon date. A curve of annual zero rates that
/// prices bonds paying annual coupons c_1 .. c_n at par on whole years therefore has the discount factors
/// P_n = (1 − c_n (P_1 + … + P_{n−1})) / (1 + c_n), and zero rates R_n = P_n^(−1/n) − 1: the bootstrap of zero rates
/// from par yields (Hull, *Options, Futures, and Other Derivatives*, chapter 4, "Interest Rates", on determining zero
/// rates and par yields). The test computes them here, independently of the code.
///
/// The bonds are in the default bond market, 30/360 (ISDA 2006 Definitions, section 4.16(f)) with unadjusted payment
/// dates, so each coupon falls a whole number of years after the base date. The base date, Friday 1 November 2019, is
/// a business day, and the quotes settle on it.
///
/// Until #25 the bootstrap threw away the root its solver returned (each knot kept the last value the solver tried),
/// solved with the derivative with respect to a parallel shift of the whole curve instead of the knot, and never
/// checked that its inputs repriced; its only test allowed a basis point.
@DisplayName("Tests for CurveBootstrapCalculations")
public class CurveBootstrapCalcTest {

    /// The bootstrap's zero rates and discount factors match the closed form to within rounding.
    private static final double RATE_TOLERANCE = 1e-12;

    /// Each input bond reprices to par to 1e-8 per 100 of face, the precision #25 asks for.
    private static final double PRICE_TOLERANCE = 1e-8;

    private static final LocalDate BASE = LocalDate.of(2019, 11, 1);

    private static final InterestRateBasis ANNUAL =
        new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.ANNUAL);

    private static final double[] PAR_COUPONS = {0.030, 0.035, 0.040, 0.0425, 0.045};

    private static YieldTermStructure parTerms(final InterestRateBasis basis, final double... coupons) {
        return parTerms(basis, BASE, Markets.DEFAULT_MARKET, coupons);
    }

    /// Par bonds maturing 1, 2, … years after the base date, quoted at their coupons in the quote market.
    private static YieldTermStructure parTerms(final InterestRateBasis basis, final LocalDate baseDate,
            final Market quoteMarket, final double... coupons) {
        BondMarket market = Markets.DEFAULT_BOND_MARKET.withBasis(basis);
        FixedCouponBond.Builder builder = FixedCouponBond.builder()
            .setBasis(basis)
            .setFirstSettleDate(baseDate);
        YieldTermStructure.Builder terms = new YieldTermStructure.Builder()
            .setMarket(market)
            .setBaseDate(baseDate);
        for (int i = 0; i < coupons.length; i++) {
            terms.addTerm(Quote.ofYield(coupons[i], baseDate, quoteMarket),
                builder.setMaturityDate(baseDate.plusYears(i + 1)).setAnnualRate(coupons[i]));
        }
        return terms.build();
    }

    /// The closed-form zero rates R_1 .. R_n of par bonds paying annual coupons on whole years.
    private static double[] closedFormZeroRates(final double... coupons) {
        double[] zeroRates = new double[coupons.length];
        double sumOfDiscountFactors = 0.0;
        for (int n = 1; n <= coupons.length; n++) {
            double discountFactor = (1.0 - coupons[n - 1] * sumOfDiscountFactors) / (1.0 + coupons[n - 1]);
            sumOfDiscountFactors += discountFactor;
            zeroRates[n - 1] = Math.pow(discountFactor, -1.0 / n) - 1.0;
        }
        return zeroRates;
    }

    /// The clean price of a bond off a curve at a zero z-spread, settling on the base date.
    private static double priceOffCurve(final Bond bond, final ZeroRateCurve curve) {
        Scenario scenario = Scenario.empty().overrideFactor(bond.getMarket().getDiscountCurveSymbol(), curve);
        LocalDate tradeDate = BASE.minusDays(1);
        return bond.priceFromZSpread(Quote.ofZSpread(0.0, tradeDate, BASE, bond.getMarket()), scenario);
    }

    @Test
    @DisplayName("the zero rates and discount factors from par bonds are the closed-form ones")
    void parBondsGiveClosedFormZeroRates() {
        ZeroRateCurve curve = CurveBootstrapCalculations.bootstrapZeroRateCurve(parTerms(ANNUAL, PAR_COUPONS),
            Scenario.empty());

        double sumOfDiscountFactors = 0.0;
        for (int n = 1; n <= PAR_COUPONS.length; n++) {
            double coupon = PAR_COUPONS[n - 1];
            double discountFactor = (1.0 - coupon * sumOfDiscountFactors) / (1.0 + coupon);
            sumOfDiscountFactors += discountFactor;
            double zeroRate = Math.pow(discountFactor, -1.0 / n) - 1.0;

            assertThat(curve.getAtYear(n)).as("zero rate at %d years", n).isCloseTo(zeroRate, within(RATE_TOLERANCE));
            assertThat(curve.discountFactor(BASE, BASE.plusYears(n))).as("discount factor at %d years", n)
                .isCloseTo(discountFactor, within(RATE_TOLERANCE));
        }
    }

    @Test
    @DisplayName("the closed form gives the zero rates worked by hand")
    void closedFormMatchesHandValues() {
        // P_1 = 1 / 1.03, P_2 = (1 - 0.035 P_1) / 1.035, R_2 = P_2^(-1/2) - 1, and so on.
        ZeroRateCurve curve = CurveBootstrapCalculations.bootstrapZeroRateCurve(parTerms(ANNUAL, PAR_COUPONS),
            Scenario.empty());
        assertThat(curve.getAtYear(1.0)).isCloseTo(0.030000000000000027, within(RATE_TOLERANCE));
        assertThat(curve.getAtYear(2.0)).isCloseTo(0.03508793596287241, within(RATE_TOLERANCE));
        assertThat(curve.getAtYear(3.0)).isCloseTo(0.040272077508518356, within(RATE_TOLERANCE));
        assertThat(curve.getAtYear(4.0)).isCloseTo(0.04288373398122647, within(RATE_TOLERANCE));
        assertThat(curve.getAtYear(5.0)).isCloseTo(0.04556605066587549, within(RATE_TOLERANCE));
    }

    @Test
    @DisplayName("every input bond reprices to par off the curve")
    void parBondsReprice() {
        YieldTermStructure terms = parTerms(ANNUAL, PAR_COUPONS);
        ZeroRateCurve curve = CurveBootstrapCalculations.bootstrapZeroRateCurve(terms, Scenario.empty());
        for (int i = 0; i < terms.getTerms().size(); i++) {
            assertThat(priceOffCurve(terms.getTerms().valueAt(i).getInstrument(), curve))
                .as("price to %s", terms.getTerms().dateAt(i))
                .isCloseTo(100.0, within(PRICE_TOLERANCE));
        }
    }

    @Test
    @DisplayName("semiannual par bonds, with coupons between the knots, reprice to par off the curve")
    void semiannualParBondsReprice() {
        InterestRateBasis semiannual =
            new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
        YieldTermStructure terms = parTerms(semiannual, PAR_COUPONS);
        ZeroRateCurve curve = CurveBootstrapCalculations.bootstrapZeroRateCurve(terms, Scenario.empty());
        for (int i = 0; i < terms.getTerms().size(); i++) {
            assertThat(priceOffCurve(terms.getTerms().valueAt(i).getInstrument(), curve))
                .as("price to %s", terms.getTerms().dateAt(i))
                .isCloseTo(100.0, within(PRICE_TOLERANCE));
        }
    }

    @Test
    @DisplayName("quotes in a T+2 market settle on a Monday base date, and give the closed-form zero rates")
    void mondayBaseDateWithTPlusTwoQuotes() {
        // Quotes in a market that settles T+2 in business days on the weekends-only calendar. The bootstrap trades
        // them on Thursday 31 October 2019, so they settle on the base date, Monday 4 November, and the zero rates are
        // the closed-form ones. Backed out in calendar days, they would trade on Saturday 2 November and settle on
        // Tuesday 5 November, a day after the base date.
        BondMarket quoteMarket = new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY)
            .setDefaultSettlementDateOffset(2)
            .build();
        LocalDate monday = LocalDate.of(2019, 11, 4);
        double[] coupons = {0.030, 0.035, 0.040};
        ZeroRateCurve curve = CurveBootstrapCalculations.bootstrapZeroRateCurve(
            parTerms(ANNUAL, monday, quoteMarket, coupons), Scenario.empty());
        double[] zeroRates = closedFormZeroRates(coupons);
        for (int n = 1; n <= coupons.length; n++) {
            assertThat(curve.getAtYear(n)).as("zero rate at %d years", n)
                .isCloseTo(zeroRates[n - 1], within(RATE_TOLERANCE));
        }
    }

    @Test
    @DisplayName("an input that the finished curve does not reprice is refused, naming its term")
    void inputTheCurveMispricesIsRefused() {
        // The first term is dated 1 November 2020, but its bond matures a year later. Its knot reprices it with the
        // rate constant beyond 2020 (constant extrapolation), but the next term's knot, at 2022, then sets the rate
        // at 2021 by interpolation, and the first bond no longer reprices.
        FixedCouponBond.Builder builder = FixedCouponBond.builder().setBasis(ANNUAL).setFirstSettleDate(BASE);
        YieldTermStructure terms = new YieldTermStructure.Builder()
            .setMarket(Markets.DEFAULT_BOND_MARKET.withBasis(ANNUAL))
            .setBaseDate(BASE)
            .addTerm(BASE.plusYears(1), builder.setMaturityDate(BASE.plusYears(2)).setAnnualRate(0.03).build(),
                Quote.ofYield(0.03, BASE))
            .addTerm(BASE.plusYears(3), builder.setMaturityDate(BASE.plusYears(3)).setAnnualRate(0.06).build(),
                Quote.ofYield(0.06, BASE))
            .build();
        assertThatExceptionOfType(CurveBootstrapException.class)
            .isThrownBy(() -> CurveBootstrapCalculations.bootstrapZeroRateCurve(terms, Scenario.empty()))
            .withMessageContaining("2020-11-01")
            .withMessageContaining("does not reprice");
    }

    @Test
    @DisplayName("an input that no zero rate within the solver's range reprices is refused, naming its maturity")
    void unrepriceableInputIsRefused() {
        // A yield of -50% prices the one-year bond at 103 / 0.5 = 206, which needs a zero rate of -50%, outside the
        // bootstrap's range of zero rates.
        YieldTermStructure terms = new YieldTermStructure.Builder()
            .setMarket(Markets.DEFAULT_BOND_MARKET.withBasis(ANNUAL))
            .setBaseDate(BASE)
            .addTerm(Quote.ofYield(-0.5, BASE), FixedCouponBond.builder().setBasis(ANNUAL).setFirstSettleDate(BASE)
                .setMaturityDate(BASE.plusYears(1)).setAnnualRate(0.03))
            .build();
        assertThatExceptionOfType(CurveBootstrapException.class)
            .isThrownBy(() -> CurveBootstrapCalculations.bootstrapZeroRateCurve(terms, Scenario.empty()))
            .withMessageContaining("2020-11-01")
            .withCauseInstanceOf(SolverException.class)
            .satisfies(e -> SolverFailures.notBracketing(e.getCause()));
    }

    @Test
    @DisplayName("the trade date is the settle delay in business days before the base date, so the quote settles on it")
    void tradeDateCountsBusinessDays() {
        // T+2 on a weekends-only calendar. The base date is Monday 4 November 2019: two business days before it is
        // Thursday 31 October, and a quote traded then settles on the Monday. Two calendar days before is Saturday 2
        // November, which settles on Tuesday 5 November.
        BondMarket market = new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY)
            .setDefaultSettlementDateOffset(2)
            .build();
        LocalDate monday = LocalDate.of(2019, 11, 4);
        Quote quote = CurveBootstrapCalculations.settlingOn(Quote.ofYield(0.03, LocalDate.of(2019, 1, 2), market),
            monday);
        assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2019, 10, 31));
        assertThat(quote.getSettleDate()).isEqualTo(monday);
    }

    @Test
    @DisplayName("a quote in the default market settles on a Monday base date, traded on the Friday before")
    void defaultMarketQuoteSettlesOnMondayBaseDate() {
        // The default market settles T+1 in business days on the weekends-only calendar (T-0042). One business day
        // before Monday 4 November 2019 is Friday 1 November, and T+1 from it is the Monday. Until T-0042 the
        // default market settled in calendar days, so the Friday trade settled on Saturday 2 November.
        LocalDate monday = LocalDate.of(2019, 11, 4);
        Quote quote = CurveBootstrapCalculations.settlingOn(
            Quote.ofYield(0.03, LocalDate.of(2019, 1, 2), Markets.DEFAULT_MARKET), monday);
        assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2019, 11, 1));
        assertThat(quote.getSettleDate()).isEqualTo(monday);
    }

    @Test
    @DisplayName("default-market quotes on a Monday base date give the closed-form zero rates")
    void mondayBaseDateWithDefaultMarketQuotes() {
        LocalDate monday = LocalDate.of(2019, 11, 4);
        double[] coupons = {0.030, 0.035, 0.040};
        ZeroRateCurve curve = CurveBootstrapCalculations.bootstrapZeroRateCurve(
            parTerms(ANNUAL, monday, Markets.DEFAULT_MARKET, coupons), Scenario.empty());
        double[] zeroRates = closedFormZeroRates(coupons);
        for (int n = 1; n <= coupons.length; n++) {
            assertThat(curve.getAtYear(n)).as("zero rate at %d years", n)
                .isCloseTo(zeroRates[n - 1], within(RATE_TOLERANCE));
        }
    }

    @Test
    @DisplayName("a curve builder given to the bootstrap with a point after the first term is refused")
    void builderWithALaterPointIsRefused() {
        // The bootstrap moves the last knot of its working curve; a point already in the builder beyond the first
        // term would be that knot instead of the term's.
        Curve.Builder builder = new DiscreteCurve.Builder().addPoint(30.0, 0.05);
        YieldTermStructure terms = parTerms(ANNUAL, PAR_COUPONS);
        assertThatIllegalArgumentException()
            .isThrownBy(() -> CurveBootstrapCalculations.bootstrapZeroRateCurve(terms, Scenario.empty(), builder))
            .withMessageStartingWith("builder: ");
    }

    @Test
    @DisplayName("a curve built from a reused builder is unchanged when the builder bootstraps again")
    void bootstrapLeavesEarlierCurvesUnchanged() {
        Curve.Builder builder = new DiscreteCurve.Builder();
        ZeroRateCurve first = CurveBootstrapCalculations.bootstrapZeroRateCurve(
            parTerms(ANNUAL, PAR_COUPONS[0]), Scenario.empty(), builder);
        double oneYear = first.getAtYear(1.0);
        builder.setLastPoint(1.0, 0.09);
        assertThat(first.getAtYear(1.0)).isEqualTo(oneYear);
        assertThat(oneYear).isCloseTo(closedFormZeroRates(new double[] {PAR_COUPONS[0]})[0], within(RATE_TOLERANCE));
    }
}
