/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.LatticeModel;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureNote;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.BenchmarkRates;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.terms.CouponPeriod;
import com.soliscode.quant.terms.CouponSegment;
import com.soliscode.quant.terms.CouponTerms;
import com.soliscode.quant.terms.FixingTime;
import com.soliscode.quant.terms.Floaters;
import com.soliscode.quant.terms.FloatingCouponTerms;
import com.soliscode.quant.terms.IndexedRate;
import com.soliscode.quant.terms.InterestAtMaturityTerms;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.LevelPayments;
import com.soliscode.quant.terms.LimitLevel;
import com.soliscode.quant.terms.NoCoupon;
import com.soliscode.quant.terms.OvernightObservation;
import com.soliscode.quant.terms.RateObservation;
import com.soliscode.quant.terms.Repayment;
import com.soliscode.quant.terms.ScheduledPrincipal;
import com.soliscode.quant.terms.Side;
import com.soliscode.quant.terms.TermRateObservation;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The par rate of a swap (F-002 requirements R-39, design sections 8.2, 16 and 17). Each figure is worked from
/// discount factors outside the library, or by hand.
@DisplayName("A swap's par rate")
class SwapParRateTest {

    static final List<Compounding> COMPOUNDINGS = List.of(CompoundingMethod.SIMPLE, CompoundingMethod.PERIODIC,
            CompoundingMethod.CONTINUOUS);

    private static final LocalDate START = Swaps.START;
    private static final LocalDate ONE_YEAR = START.plusYears(1);
    private static final LocalDate TWO_YEARS = START.plusYears(2);
    private static final Period QUARTER = Period.ofMonths(3);
    private static final Period YEAR = Period.ofYears(1);
    private static final Symbol<RatePath> OTHER = Symbol.of("T-0099 Other", RatePath.class);
    private static final double ROUNDING = 1e-12;
    private static final double REPRICED = 1e-10;

    private static Scenario oneCurve(final ZeroRateCurve curve) {
        return Swaps.scenario(Swaps.MARKET, curve, Swaps.path(Floaters.INDEX, curve, QUARTER));
    }

    private static Scenario constants(final double index, final double other) {
        return Swaps.scenario(Swaps.MARKET, Swaps.curveThrough(START, 0.95), Swaps.constant(index))
                .overrideFactor(OTHER, Swaps.constant(other));
    }

    private static Analysis analyze(final Swap swap, final LocalDate date, final Scenario scenario,
            final SolverConfig config) {
        return PricingEngine.of(PricingContext.builder(scenario).setParRateSolverConfig(config).build())
                .analyze(swap, Quote.ofOAS(0.0, date, swap.getMarket()), Measures.PAR_RATE);
    }

    private static SolverConfig bounds(final double min, final double max) {
        return new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-10, 100, min, max);
    }

    private static double parRate(final Swap swap, final Scenario scenario, final double min, final double max) {
        return analyze(swap, START, scenario, bounds(min, max)).getDouble(Measures.PAR_RATE);
    }

    private static MeasureErrorKind failure(final Analysis analysis) {
        return ((MeasureResult.Failure<?>) analysis.result(Measures.PAR_RATE)).kind();
    }

    private static Leg repaid(final Leg leg, final List<Repayment> repayments) {
        return leg.toBuilder().setPrincipal(new ScheduledPrincipal(repayments)).build();
    }

    private static double factor(final LocalDate date) {
        return Swaps.factor(START, 0.03, 0.05, date);
    }

    @Test
    @DisplayName("On one curve it is [P(T0) − P(Tn)] / Σ τP, before the swap starts too")
    void oneCurve() {
        final LocalDate start = LocalDate.of(2026, 3, 10);
        final Swap swap = Swaps.swap(
                Swaps.leg(Side.PAY, start, start.plusYears(2), Swaps.fixed(0.02), Swaps.every(YEAR)),
                Swaps.leg(Side.RECEIVE, start, start.plusYears(2), Swaps.floating(Floaters.INDEX, 0.0),
                        Swaps.every(QUARTER)));
        final double expected = (factor(start) - factor(start.plusYears(2)))
                / (factor(start.plusYears(1)) + factor(start.plusYears(2)));

        assertThat(swap.parRate(START, oneCurve(Floaters.curve(START, 0.03, 0.05))))
                .isCloseTo(expected, within(ROUNDING));
    }

    @ParameterizedTest
    @FieldSource("COMPOUNDINGS")
    @DisplayName("A swap at its par rate is worth nothing, whatever the fixed coupon's compounding")
    void reprices(final Compounding method) {
        final Scenario scenario = oneCurve(Floaters.curve(START, 0.03, 0.05));
        final Leg floating = Swaps.leg(Side.RECEIVE, START, TWO_YEARS, Swaps.floating(Floaters.INDEX, 0.001),
                Swaps.every(QUARTER));
        final Swap swap = Swaps.swap(Swaps.leg(Side.PAY, START, TWO_YEARS, Swaps.fixed(0.0,
                DayCounts.THIRTY_360_ISDA, method), Swaps.every(YEAR)), floating);
        final double par = swap.parRate(START, scenario);
        final Swap struck = Swaps.swap(Swaps.leg(Side.PAY, START, TWO_YEARS, Swaps.fixed(par,
                DayCounts.THIRTY_360_ISDA, method), Swaps.every(YEAR)), floating);

        assertThat(par).isBetween(0.02, 0.05);
        assertThat(struck.presentValue(START, scenario)).isCloseTo(0.0, within(REPRICED));
    }

    @Test
    @DisplayName("One continuous payment in a year, discounted at 0.95, has ln(1/0.95)")
    void continuous() {
        final ZeroRateCurve curve = Swaps.curveThrough(START, 0.95);
        final Swap swap = Swaps.swap(
                Swaps.oneYear(Side.PAY, Swaps.fixed(0.0, DayCounts.THIRTY_360_ISDA, CompoundingMethod.CONTINUOUS)),
                Swaps.oneYear(Side.RECEIVE, Swaps.floating(Floaters.INDEX, 0.0)));
        final double par = swap.parRate(START, Swaps.scenario(Swaps.MARKET, curve, Swaps.path(Floaters.INDEX, curve,
                YEAR)));

        assertThat(par).isCloseTo(Math.log(1.0 / 0.95), within(1e-11)).isCloseTo(0.05129329, within(5e-9));
    }

    @Test
    @DisplayName("Of two floating legs it is the spread of the first, whichever side that is")
    void basisSwap() {
        final ZeroRateCurve curve = Floaters.curve(START, 0.03, 0.05);
        final Scenario scenario = oneCurve(curve).overrideFactor(OTHER, Swaps.path(OTHER,
                Floaters.curve(START, 0.035, 0.055), Period.ofMonths(6)));
        final Leg quarterly = Swaps.leg(Side.PAY, START, ONE_YEAR, Swaps.floating(Floaters.INDEX, 0.0),
                Swaps.every(QUARTER));
        final Leg semiannual = Swaps.leg(Side.RECEIVE, START, ONE_YEAR, Swaps.floating(OTHER, 0.0),
                Swaps.every(Period.ofMonths(6)));
        final LocalDate half = START.plusMonths(6);
        final double ofIndex = 1.0 - factor(ONE_YEAR);
        final double ofOther = (1.0 / otherFactor(half) - 1.0) * factor(half)
                + (otherFactor(half) / otherFactor(ONE_YEAR) - 1.0) * factor(ONE_YEAR);
        // The quarters of 2026 have 90, 91, 92 and 92 days, and its halves 181 and 184.
        final double quarters = (90.0 * factor(START.plusMonths(3)) + 91.0 * factor(half)
                + 92.0 * factor(START.plusMonths(9)) + 92.0 * factor(ONE_YEAR)) / 360.0;
        final double halves = (181.0 * factor(half) + 184.0 * factor(ONE_YEAR)) / 360.0;

        assertThat(Swaps.swap(quarterly, semiannual).parRate(START, scenario))
                .isCloseTo((ofOther - ofIndex) / quarters, within(ROUNDING));
        assertThat(Swaps.swap(semiannual, quarterly).parRate(START, scenario))
                .isCloseTo((ofIndex - ofOther) / halves, within(ROUNDING));
    }

    private static double otherFactor(final LocalDate date) {
        return Swaps.factor(START, 0.035, 0.055, date);
    }

    @Test
    @DisplayName("A floor makes the spread one that is solved for, and noted")
    void basisSwapWithFloor() {
        final IndexedRate floored = IndexedRate.of(Floaters.INDEX, 0.0).withLimits(Optional.empty(),
                Optional.of(0.05), LimitLevel.PERIOD_RATE);
        final Leg other = Swaps.oneYear(Side.RECEIVE, Swaps.floating(OTHER, 0.0));
        final Scenario scenario = constants(0.03, 0.06);
        // The leg pays the greater of 3% + x and 5%, against 6%.
        final Analysis analysis = analyze(Swaps.swap(Swaps.oneYear(Side.PAY, Swaps.floating(floored)), other), START,
                scenario, null);
        final double par = analysis.getDouble(Measures.PAR_RATE);

        assertThat(par).isCloseTo(0.03, within(REPRICED));
        assertThat(analysis.getNotes(Measures.PAR_RATE)).contains(MeasureNote.INTRINSIC_LIMITS);
        assertThat(Swaps.swap(Swaps.oneYear(Side.PAY, Swaps.floating(floored.withSpread(par))), other)
                .presentValue(START, scenario)).isCloseTo(0.0, within(REPRICED));
    }

    @Test
    @DisplayName("A fixed leg comes before a floating one that the terms have first")
    void fixedLegComesFirst() {
        final Leg fixed = Swaps.oneYear(Side.RECEIVE, Swaps.fixed(0.01));
        final Leg floating = Swaps.oneYear(Side.PAY, Swaps.floating(Floaters.INDEX, 0.0));

        // 3% on Actual/360 over 365 days is 3.0417% on 30/360.
        assertThat(Swaps.swap(floating, fixed).parRate(START, constants(0.03, 0.0)))
                .isCloseTo(0.03 * 365.0 / 360.0, within(ROUNDING));
    }

    @Test
    @DisplayName("Interest paid once, at maturity, has a par rate, as a zero-coupon swap's does")
    void interestAtMaturity() {
        final CouponTerms atMaturity = new InterestAtMaturityTerms(0.0, new InterestRateBasis(
                DayCounts.ACTUAL_365_FIXED, CompoundingMethod.SIMPLE, Frequency.ANNUAL));
        final Swap swap = Swaps.swap(Swaps.leg(Side.PAY, START, TWO_YEARS, atMaturity, Swaps.every(YEAR)),
                Swaps.leg(Side.RECEIVE, START, TWO_YEARS, Swaps.floating(Floaters.INDEX, 0.0),
                        Swaps.every(QUARTER)));

        assertThat(swap.parRate(START, oneCurve(Floaters.curve(START, 0.03, 0.05))))
                .isCloseTo((1.0 / factor(TWO_YEARS) - 1.0) / 2.0, within(ROUNDING));
    }

    @Test
    @DisplayName("Level payments are made anew at each rate: 5.3588%, not the formula's 4.8649%")
    void levelPayments() {
        final Leg level = Swaps.leg(Side.PAY, START, TWO_YEARS, Swaps.fixed(0.04), Swaps.every(YEAR)).toBuilder()
                .setPrincipal(new LevelPayments()).build();

        assertThat(Swaps.swap(level, Swaps.worthPar(Side.RECEIVE, START, TWO_YEARS))
                .parRate(START, oneCurve(Swaps.curveThrough(START, 0.95, 0.90))))
                .isCloseTo(0.053588, within(5e-7));
    }

    @Test
    @DisplayName("Thirty years of monthly level payments cannot be made at 20%, so a lower bound is needed")
    void longLevelPayments() {
        final LocalDate maturity = START.plusYears(30);
        final CouponTerms coupon = Swaps.fixed(0.04, DayCounts.ACTUAL_360, CompoundingMethod.SIMPLE);
        final Leg level = Swaps.leg(Side.PAY, START, maturity, coupon, Swaps.every(Period.ofMonths(1))).toBuilder()
                .setPrincipal(new LevelPayments()).build();
        final Leg par = Swaps.worthPar(Side.RECEIVE, START, maturity);
        final Scenario scenario = oneCurve(Swaps.curveThrough(START, 0.95));
        final Analysis analysis = analyze(Swaps.swap(level, par), START, scenario, null);

        assertThat(failure(analysis)).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        assertThat(analysis.result(Measures.PAR_RATE).toString()).contains("principal");

        final double rate = parRate(Swaps.swap(level, par), scenario, 0.0, 0.10);
        final Leg struck = level.toBuilder().setCoupons(List.of(new CouponSegment(START,
                coupon.withRate(rate).orElseThrow(), level.coupons().getFirst().schedule()))).build();
        assertThat(Swaps.swap(struck, par).presentValue(START, scenario)).isCloseTo(0.0, within(REPRICED));
    }

    @Test
    @DisplayName("An amortizing swap's par rate is from a formula, its repayments cancelling")
    void amortizing() {
        final List<Repayment> half = List.of(new Repayment(ONE_YEAR, 50.0, 100.0),
                new Repayment(TWO_YEARS, 50.0, 100.0));
        final Swap swap = Swaps.swap(
                repaid(Swaps.leg(Side.PAY, START, TWO_YEARS, Swaps.fixed(0.0), Swaps.every(YEAR)), half),
                repaid(Swaps.leg(Side.RECEIVE, START, TWO_YEARS, Swaps.floating(Floaters.INDEX, 0.0),
                        Swaps.every(YEAR)), half));
        final ZeroRateCurve curve = Swaps.curveThrough(START, 0.95, 0.90);
        // The index over a year: 1/0.95 − 1, and 0.95/0.90 − 1, the second on half of the notional.
        final double expected = (0.05 + 0.5 * 0.05) / (0.95 + 0.5 * 0.90);

        assertThat(swap.parRate(START, Swaps.scenario(Swaps.MARKET, curve, Swaps.path(Floaters.INDEX, curve, YEAR))))
                .isCloseTo(expected, within(ROUNDING));
    }

    /// Reads the index once, and compounds it with the spread over four quarters.
    private record CompoundsTheSpread() implements RateObservation {

        @Override
        public double periodRate(final BenchmarkRates index, final IndexedRate rate, final InterestRateBasis basis,
                final CouponPeriod period) {
            final double observed = index.getAtDate(period.scheduled().getStartDate());
            return Math.pow(1.0 + (observed + rate.spread()) / 4.0, 4.0) - 1.0;
        }
    }

    @Test
    @DisplayName("A caller's observation that compounds the spread is solved for: 0.9089%")
    void spreadThatIsCompounded() {
        final InterestRateBasis thirty360 = Floaters.simple(DayCounts.THIRTY_360_ISDA);
        final Swap swap = Swaps.swap(
                Swaps.oneYear(Side.PAY, new FloatingCouponTerms(IndexedRate.of(Floaters.INDEX, 0.0), thirty360,
                        new CompoundsTheSpread())),
                Swaps.oneYear(Side.RECEIVE, new FloatingCouponTerms(IndexedRate.of(OTHER, 0.0), thirty360,
                        new TermRateObservation(0, Calendars.NONE,
                                FixingTime.IN_ADVANCE))));

        assertThat(swap.parRate(START, constants(0.04, 0.05))).isCloseTo(0.009089, within(5e-7));
    }

    /// Pays (x − 5%)² − 0.25% at a rate x.
    private record TurnsBack(double rate) implements CouponTerms {

        @Override
        public InterestPayment coupon(final CouponPeriod period) {
            return Swaps.fixed((rate - 0.05) * (rate - 0.05) - 0.0025).coupon(period);
        }

        @Override
        public Optional<CouponTerms> withRate(final double newRate) {
            return Optional.of(new TurnsBack(newRate));
        }
    }

    @Test
    @DisplayName("Two rates between bounds of equal values are not found until the bounds say which is meant")
    void rootsBetweenEqualBounds() {
        final Swap swap = Swaps.swap(Swaps.oneYear(Side.PAY, new TurnsBack(0.0)),
                Swaps.oneYear(Side.RECEIVE, Swaps.floating(Floaters.INDEX, 0.0)));
        final Scenario scenario = constants(0.0, 0.0);

        assertThat(failure(analyze(swap, START, scenario, null))).isEqualTo(MeasureErrorKind.NOT_CONVERGED);
        assertThat(parRate(swap, scenario, 0.05, 0.20)).isCloseTo(0.10, within(REPRICED));
        assertThat(parRate(swap, scenario, -0.10, 0.05)).isCloseTo(0.0, within(REPRICED));
    }

    @Test
    @DisplayName("A floor on each day of a compounded leg gives two par spreads: −4.7814% and 2.4540%")
    void dailyFloor() {
        final IndexedRate floored = IndexedRate.of(Floaters.INDEX, 0.0).withLimits(Optional.empty(),
                Optional.of(0.05), LimitLevel.RATE_DAILY);
        final Swap swap = Swaps.swap(
                Swaps.oneYear(Side.PAY, new FloatingCouponTerms(floored, Floaters.ACT_360,
                        OvernightObservation.compounded(Calendars.NONE))),
                Swaps.oneYear(Side.RECEIVE, Swaps.floating(OTHER, 0.0)));
        final Scenario scenario = constants(0.03, 0.055);

        assertThat(failure(analyze(swap, START, scenario, null))).isEqualTo(MeasureErrorKind.NOT_CONVERGED);
        assertThat(parRate(swap, scenario, -0.10, 0.0)).isCloseTo(-0.047814, within(5e-7));
        assertThat(parRate(swap, scenario, 0.0, 0.20)).isCloseTo(0.024540, within(5e-7));
    }

    @Test
    @DisplayName("After the last payment no one rate is the par rate, in the formula and in the solver")
    void afterTheLastPayment() {
        final Leg floating = Swaps.oneYear(Side.RECEIVE, Swaps.floating(Floaters.INDEX, 0.0));
        final Scenario scenario = Swaps.scenario(Swaps.MARKET, Swaps.curveThrough(ONE_YEAR, 0.95),
                Swaps.constant(0.03));

        for (final Compounding method : List.of(CompoundingMethod.SIMPLE, CompoundingMethod.CONTINUOUS)) {
            final Swap swap = Swaps.swap(Swaps.oneYear(Side.PAY, Swaps.fixed(0.04, DayCounts.THIRTY_360_ISDA,
                    method)), floating);
            assertThat(failure(analyze(swap, ONE_YEAR, scenario, null))).as(method.toString())
                    .isEqualTo(MeasureErrorKind.INVALID_INPUT);
        }
    }

    @Test
    @DisplayName("A leg with no rate, or a rate on some of its segments only, has no par rate")
    void noLegWithARate() {
        final CouponTerms own = period -> Swaps.fixed(0.05).coupon(period);
        final Leg plain = Swaps.oneYear(Side.PAY, own);
        final Leg none = Swaps.oneYear(Side.RECEIVE, own);
        final Scenario scenario = constants(0.03, 0.05);
        final Leg mixed = Swaps.leg(Side.PAY, START, TWO_YEARS, own, Swaps.every(YEAR)).toBuilder()
                .addCoupons(new CouponSegment(ONE_YEAR, Swaps.fixed(0.05), Swaps.every(YEAR).build())).build();
        final Leg fixedThenFloating = Swaps.leg(Side.PAY, START, TWO_YEARS, Swaps.fixed(0.05), Swaps.every(YEAR))
                .toBuilder().addCoupons(new CouponSegment(ONE_YEAR, Swaps.floating(Floaters.INDEX, 0.0),
                        Swaps.every(YEAR).build())).build();

        for (final Leg leg : List.of(plain, mixed, fixedThenFloating)) {
            assertThat(failure(analyze(Swaps.swap(leg, none), START, scenario, null)))
                    .isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
        }
    }

    @Test
    @DisplayName("A segment with no coupon is passed over, and the rate is of the others")
    void segmentWithNoCoupon() {
        final Leg late = Swaps.leg(Side.PAY, START, TWO_YEARS, Swaps.fixed(0.0), Swaps.every(YEAR)).toBuilder()
                .setCoupons(List.of(new CouponSegment(START, new NoCoupon(), Swaps.every(YEAR).build()),
                        new CouponSegment(ONE_YEAR, Swaps.fixed(0.0), Swaps.every(YEAR).build()))).build();
        final Swap swap = Swaps.swap(late, Swaps.leg(Side.RECEIVE, START, TWO_YEARS,
                Swaps.floating(Floaters.INDEX, 0.0), Swaps.every(QUARTER)));

        assertThat(swap.parRate(START, oneCurve(Swaps.curveThrough(START, 0.95, 0.90))))
                .isCloseTo(0.10 / 0.90, within(ROUNDING));
    }

    @Test
    @DisplayName("Newton's method is Brent's here, with a note, and the formula asks no solver")
    void newton() {
        final SolverConfig newton = new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-12, 1e-10, 100, 0.0, 0.01);
        final Leg floating = Swaps.oneYear(Side.RECEIVE, Swaps.floating(Floaters.INDEX, 0.0));
        final Swap solved = Swaps.swap(Swaps.oneYear(Side.PAY, Swaps.fixed(0.0, DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.CONTINUOUS)), floating);
        final Scenario scenario = constants(0.0072, 0.0);
        final Analysis analysis = analyze(solved, START, scenario, newton);

        assertThat(analysis.getDouble(Measures.PAR_RATE)).isCloseTo(Math.log1p(0.0072 * 365.0 / 360.0),
                within(REPRICED));
        assertThat(analysis.getNotes(Measures.PAR_RATE)).containsExactly(MeasureNote.SOLVER_FALLBACK);

        final Analysis linear = analyze(Swaps.swap(Swaps.oneYear(Side.PAY, Swaps.fixed(0.0)), floating), START,
                constants(0.036, 0.0), newton);
        assertThat(linear.getDouble(Measures.PAR_RATE)).isCloseTo(0.0365, within(ROUNDING));
        assertThat(linear.getNotes(Measures.PAR_RATE)).isEmpty();
    }

    @Test
    @DisplayName("A held lattice's own curve is used where the scenario has no other")
    void heldLattice() {
        final ZeroRateCurve curve = Swaps.curveThrough(START, 0.95, 0.90);
        final RateLattice lattice = new RateLattice(List.of(START, ONE_YEAR, TWO_YEARS), curve,
                new ConstantFactorPath<>(0.1));
        final Scenario scenario = Floaters.scenario(Swaps.path(Floaters.INDEX, curve, YEAR))
                .overrideFactor(Swaps.MARKET.getDiscountLatticeSymbol(), lattice);
        final Swap swap = Swaps.swap(Swaps.leg(Side.PAY, START, TWO_YEARS, Swaps.fixed(0.0), Swaps.every(YEAR)),
                Swaps.leg(Side.RECEIVE, START, TWO_YEARS, Swaps.floating(Floaters.INDEX, 0.0), Swaps.every(YEAR)));
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario)
                .setModel(LatticeModel.bdt(LatticeModel.Scope.ALL)).build())
                .analyze(swap, Quote.ofOAS(0.0, START, Swaps.MARKET), Measures.PAR_RATE);

        assertThat(analysis.getDouble(Measures.PAR_RATE)).isCloseTo(0.10 / 1.85, within(ROUNDING));
        assertThat(analysis.getCurve()).containsSame(curve);
    }
}
