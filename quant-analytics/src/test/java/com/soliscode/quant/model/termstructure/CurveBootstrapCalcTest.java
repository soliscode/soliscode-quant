/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.termstructure;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.Instrument;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverFailures;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.model.curve.DiscreteCurve;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.TestEngines;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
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
///
/// Since #74 each term is priced by the pricing engine, under the context a function gives its bond, or its market's
/// (F-001 design section 22.4a): a term's own option convention is set there.
@DisplayName("Tests for CurveBootstrapCalculations")
public class CurveBootstrapCalcTest {

    private static final LocalDate CHANGE = LocalDate.of(2027, 10, 11);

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
        Bond.Builder builder = Bond.builder()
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
    private static double priceOffCurve(final Instrument<BondMarket> bond, final ZeroRateCurve curve) {
        Scenario scenario = Scenario.empty().overrideFactor(bond.getMarket().getDiscountCurveSymbol(), curve);
        LocalDate tradeDate = BASE.minusDays(1);
        return bond.analyze(Quote.ofZSpread(0.0, tradeDate, BASE, bond.getMarket()), Set.of(Measures.PRICE), scenario)
            .getDouble(Measures.PRICE);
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
        Bond.Builder builder = Bond.builder().setBasis(ANNUAL).setFirstSettleDate(BASE);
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
            .addTerm(Quote.ofYield(-0.5, BASE), Bond.builder().setBasis(ANNUAL).setFirstSettleDate(BASE)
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

    /// A market on the weekends-only calendar whose lag changes on Monday 11 October 2027, the date the United Kingdom
    /// and the European Union move to T+1.
    private static BondMarket.Builder changing(final int days) {
        return new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET).setDefaultCalendar(Calendars.WEEKENDS_ONLY)
            .setDefaultSettlementDateOffset(days);
    }

    private static LocalDate settledOn(final LocalDate baseDate, final BondMarket market) {
        final Quote quote = CurveBootstrapCalculations.settlingOn(Quote.ofYield(0.03, LocalDate.of(2027, 1, 4),
                market), baseDate);
        return quote.getSettleDate();
    }

    @Test
    @DisplayName("the bootstrap's quotes settle on their base date on either side of a shorter lag")
    void bootstrapAcrossAShorterLag() {
        final BondMarket market = changing(2).setSettlementChange(CHANGE, 1).build();
        for (final LocalDate base : List.of(CHANGE.minusDays(3), CHANGE, CHANGE.plusDays(1),
                CHANGE.plusDays(2))) {
            assertThat(settledOn(base, market)).isEqualTo(base);
        }
        // The Monday is T+2 from the Thursday; one business day before it is the Friday, which is still T+2.
        assertThat(CurveBootstrapCalculations.settlingOn(Quote.ofYield(0.03, CHANGE.minusDays(3), market), CHANGE)
                .getTradeDate())
                .isEqualTo(CHANGE.minusDays(4));
    }

    @Test
    @DisplayName("where the lag lengthens, the bootstrap's quotes for a date no trade settles on settle after it")
    void bootstrapAcrossALongerLag() {
        final BondMarket market = changing(1).setSettlementChange(CHANGE, 2).build();
        assertThat(settledOn(CHANGE, market)).isEqualTo(CHANGE);
        assertThat(settledOn(CHANGE.plusDays(1), market)).isEqualTo(CHANGE.plusDays(2));
        assertThat(settledOn(CHANGE.plusDays(2), market)).isEqualTo(CHANGE.plusDays(2));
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
    // ----------------------------------------------------------------------------------------------------------------
    // The bootstrap through the engine, with a context for each term (F-001 design section 22.4a, #74)
    // ----------------------------------------------------------------------------------------------------------------

    /// An 8% bond callable at par a year before it matures: at yields of 2% to 3% its coupon puts it far above par,
    /// so the default market's convention, `ALL_OPTIMAL`, calls it, on the yield and on the curve; `ALL_NEVER` never
    /// does. On a curve of one flat knot the call changes nothing (the yield and the curve are then the same rate), so
    /// each test puts a term quoted at another yield before it.
    private static Bond premiumCallable(final int years) {
        return Bond.builder()
            .setBasis(ANNUAL)
            .setFirstSettleDate(BASE)
            .setMaturityDate(BASE.plusYears(years))
            .setAnnualRate(0.08)
            .addOption(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(BASE.plusYears(years - 1), 0),
                false))
            .build();
    }

    private static Bond premiumBullet(final int years) {
        return Bond.builder()
            .setBasis(ANNUAL)
            .setFirstSettleDate(BASE)
            .setMaturityDate(BASE.plusYears(years))
            .setAnnualRate(0.08)
            .build();
    }

    /// A term structure of two bonds, the first quoted at a yield of 2% and the second at 3%.
    private static YieldTermStructure termsOf(final Bond first, final Bond second) {
        return new YieldTermStructure.Builder()
            .setMarket(Markets.DEFAULT_BOND_MARKET.withBasis(ANNUAL))
            .setBaseDate(BASE)
            .addTerm(first.getMaturityDate(), first, Quote.ofYield(0.02, BASE, Markets.DEFAULT_MARKET))
            .addTerm(second.getMaturityDate(), second, Quote.ofYield(0.03, BASE, Markets.DEFAULT_MARKET))
            .build();
    }

    private static PricingContext neverCalled(final Instrument<BondMarket> bond) {
        return TestEngines.withConvention(bond, Scenario.empty(), OptionConventions.ALL_NEVER);
    }

    @Test
    @DisplayName("a callable term priced under ALL_NEVER by its context gives the curve of the same bond with no call")
    void contextConventionForATerm() {
        ZeroRateCurve neverCalled = CurveBootstrapCalculations.bootstrapZeroRateCurve(
            termsOf(premiumBullet(1), premiumCallable(3)), CurveBootstrapCalcTest::neverCalled);
        ZeroRateCurve bullet = CurveBootstrapCalculations.bootstrapZeroRateCurve(
            termsOf(premiumBullet(1), premiumBullet(3)), Scenario.empty());
        ZeroRateCurve marketDefault = CurveBootstrapCalculations.bootstrapZeroRateCurve(
            termsOf(premiumBullet(1), premiumCallable(3)), Scenario.empty());
        assertThat(neverCalled.getAtYear(1.0)).isCloseTo(bullet.getAtYear(1.0), within(RATE_TOLERANCE));
        assertThat(neverCalled.getAtYear(3.0)).isCloseTo(bullet.getAtYear(3.0), within(RATE_TOLERANCE));
        // Under the market's convention the call is exercised, so the knot is another.
        assertThat(Math.abs(marketDefault.getAtYear(3.0) - bullet.getAtYear(3.0))).isGreaterThan(1e-6);
    }

    @Test
    @DisplayName("a function can give each term its own convention: one curve of a callable never called and one "
        + "called")
    void mixedConventions() {
        Bond first = premiumCallable(2);
        Bond second = premiumCallable(4);
        YieldTermStructure terms = termsOf(first, second);
        ZeroRateCurve mixed = CurveBootstrapCalculations.bootstrapZeroRateCurve(terms,
            bond -> bond == first ? neverCalled(bond) : PricingContext.forInstrument(bond, Scenario.empty()));
        ZeroRateCurve allNever = CurveBootstrapCalculations.bootstrapZeroRateCurve(terms,
            CurveBootstrapCalcTest::neverCalled);
        // The first knot depends on the first term only.
        assertThat(mixed.getAtYear(2.0)).isEqualTo(allNever.getAtYear(2.0));
        assertThat(Math.abs(mixed.getAtYear(4.0) - allNever.getAtYear(4.0))).isGreaterThan(1e-6);
        // The second term reprices off the mixed curve under its market's convention.
        Scenario onMixed = Scenario.empty().overrideFactor(second.getMarket().getDiscountCurveSymbol(), mixed);
        Quote quote = CurveBootstrapCalculations.settlingOn(terms.getTerms().valueAt(1).getQuote(), BASE);
        double target = second.presentValueFromQuote(quote, Scenario.empty());
        double repriced = second.presentValueFromQuote(Quote.ofZSpread(0.0, quote.getTradeDate(), BASE,
            second.getMarket()), onMixed);
        assertThat(repriced).isCloseTo(target,
            within(CurveBootstrapCalculations.REPRICING_TOLERANCE * Math.max(Math.abs(target), 1.0)));
    }

    /// A curve builder that records the points the bootstrap adds, the seed of each knot.
    private static final class RecordingBuilder implements Curve.Builder {
        private final Curve.Builder delegate;
        private final List<Double> added;

        RecordingBuilder(final Curve.Builder delegateArg, final List<Double> addedArg) {
            this.delegate = delegateArg;
            this.added = addedArg;
        }

        @Override
        public Curve.Builder addPoint(final double xValue, final double yValue) {
            added.add(yValue);
            delegate.addPoint(xValue, yValue);
            return this;
        }

        @Override
        public Curve.Builder setLastPoint(final double xValue, final double yValue) {
            delegate.setLastPoint(xValue, yValue);
            return this;
        }

        @Override
        public Curve.Builder copy() {
            return new RecordingBuilder(delegate.copy(), new ArrayList<>());
        }

        @Override
        public Curve.Builder clearPoints() {
            delegate.clearPoints();
            return this;
        }

        @Override
        public Curve build() {
            return delegate.build();
        }
    }

    @Test
    @DisplayName("a yield quote on a basis of its own seeds its knot with the quoted number, and gives the same curve "
        + "through either overload")
    void yieldQuoteOnItsOwnBasis() {
        InterestRateBasis semiannual =
            new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
        Bond bond = premiumBullet(3);
        YieldQuote quote = new YieldQuote(0.0325, BASE.minusDays(1), BASE, Markets.DEFAULT_MARKET, semiannual);
        YieldTermStructure terms = new YieldTermStructure.Builder()
            .setMarket(Markets.DEFAULT_BOND_MARKET.withBasis(ANNUAL))
            .setBaseDate(BASE)
            .addTerm(bond.getMaturityDate(), bond, quote)
            .build();
        List<Double> seeds = new ArrayList<>();
        ZeroRateCurve viaContext = CurveBootstrapCalculations.bootstrapZeroRateCurve(terms,
            b -> PricingContext.forInstrument(b, Scenario.empty()), new RecordingBuilder(newDiscreteBuilder(), seeds));
        assertThat(seeds).containsExactly(0.0325);
        ZeroRateCurve viaScenario = CurveBootstrapCalculations.bootstrapZeroRateCurve(terms, Scenario.empty());
        assertThat(viaContext.getAtYear(3.0)).isEqualTo(viaScenario.getAtYear(3.0));
        assertThat(priceOffCurve(bond, viaScenario)).isCloseTo(bond.priceFromQuote(
            CurveBootstrapCalculations.settlingOn(quote, BASE), Scenario.empty()), within(PRICE_TOLERANCE));
    }

    private static Curve.Builder newDiscreteBuilder() {
        return new DiscreteCurve.Builder()
            .setInterpolation(InterpolationMethods.LINEAR)
            .setLowerExtrapolation(ExtrapolationMethods.CONSTANT)
            .setHigherExtrapolation(ExtrapolationMethods.CONSTANT);
    }

    @Test
    @DisplayName("a spread quote whose benchmark the scenario lacks still throws MissingFactorException")
    void missingBenchmark() {
        Symbol<RatePath> benchmark = Symbol.of("T-0074 benchmark", RatePath.class);
        YieldTermStructure terms = new YieldTermStructure.Builder()
            .setMarket(Markets.DEFAULT_BOND_MARKET.withBasis(ANNUAL))
            .setBaseDate(BASE)
            .addTerm(BASE.plusYears(1), premiumBullet(1), Quote.ofSpread(0.01, benchmark, BASE))
            .build();
        assertThatExceptionOfType(MissingFactorException.class)
            .isThrownBy(() -> CurveBootstrapCalculations.bootstrapZeroRateCurve(terms, Scenario.empty()));
    }

    @Test
    @DisplayName("a null function, or a null context it gives, is refused naming contextFor")
    void nullContextForIsRefused() {
        YieldTermStructure terms = parTerms(ANNUAL, PAR_COUPONS[0]);
        assertThatNullPointerException()
            .isThrownBy(() -> CurveBootstrapCalculations.bootstrapZeroRateCurve(terms,
                (Function<Instrument<BondMarket>, PricingContext>) null))
            .withMessage("contextFor");
        assertThatNullPointerException()
            .isThrownBy(() -> CurveBootstrapCalculations.bootstrapZeroRateCurve(terms, bond -> null))
            .withMessage("contextFor");
    }
}
