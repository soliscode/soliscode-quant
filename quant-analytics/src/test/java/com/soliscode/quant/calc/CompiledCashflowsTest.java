/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.calc.CompiledCashflows.Cycle;
import com.soliscode.quant.calc.CompiledCashflows.Discounting;
import com.soliscode.quant.calc.CompiledCashflows.Scratch;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.MarketConvention.FinalPeriodStart;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.model.curve.DiscreteCurve;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The compiled walk's discountings and solves (F-001 design section 14.1): the derivative's closed form and its
/// absence, the fall-back to `BRENT`, the refusals that propagate, the curve's discounting against
/// `ZeroRateCurve`'s, and the solve's scratch.
///
/// The bond: 5% semiannual coupons on 100 from 15 January 2025 to 15 January 2030, on 30/360, settled 1 March 2025.
@DisplayName("The compiled walk's discountings and solves")
class CompiledCashflowsTest {

    private static final InterestRateBasis PERIODIC = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, PERIODIC.withCompounding(CompoundingMethod.SIMPLE));
    private static final LocalDate SETTLE = LocalDate.of(2025, 3, 1);
    private static final Cycle CYCLE = new Cycle(LocalDate.of(2025, 7, 15), LocalDate.of(2026, 7, 15));
    /// The yield solver of the US markets, whose accuracy of 1e-12 lets a Newton and a Brent root be compared.
    private static final SolverConfig CONFIG = new SolverConfig(1e-12, 1e-8, 200, -0.5, 1.0);
    /// The calls of the test compoundings' `DerivativeStructure` factor, which only a solve that differentiates makes.
    private static final java.util.concurrent.atomic.AtomicInteger DIFFERENTIATED =
            new java.util.concurrent.atomic.AtomicInteger();

    /// 30/360, refusing a date after 2028, as a calendar day count refuses the years it does not cover.
    private static final DayCount REFUSES_AFTER_2028 = new DayCount() {
        @Override
        public String name() {
            return "30/360 to 2028";
        }

        @Override
        public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
            return DayCounts.THIRTY_360_ISDA.daysBetween(firstDate, secondDate);
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
            if (secondDate.getYear() > 2028) {
                throw new IllegalStateException("no year fraction to " + secondDate);
            }
            return DayCounts.THIRTY_360_ISDA.yearFraction(firstDate, secondDate);
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate,
                final LocalDate refPeriodStart, final LocalDate refPeriodEnd) {
            return yearFraction(firstDate, secondDate);
        }
    };


    /// Periodic compounding without the derivative's closed form: the default's.
    private static final Compounding NO_DERIVATIVE = new Delegating(CompoundingMethod.PERIODIC);

    /// Periodic compounding passing every call on, the derivative included, to one that has none.
    private static final Compounding DELEGATES_TO_NONE = new Delegating(NO_DERIVATIVE) {
        @Override
        public double discountFactorDerivative(final double annualRate, final double years,
                final Frequency frequency) {
            return NO_DERIVATIVE.discountFactorDerivative(annualRate, years, frequency);
        }
    };

    /// Periodic compounding with the derivative, refusing a rate of zero.
    private static final Compounding REFUSES_ZERO = new Delegating(CompoundingMethod.PERIODIC) {
        @Override
        public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
            if (annualRate == 0.0) {
                throw new IllegalArgumentException("annualRate must not be zero");
            }
            return super.compoundFactor(annualRate, years, frequency);
        }

        @Override
        public double discountFactorDerivative(final double annualRate, final double years,
                final Frequency frequency) {
            return CompoundingMethod.PERIODIC.discountFactorDerivative(annualRate, years, frequency);
        }
    };

    /// Periodic compounding with the derivative, whose discount factor refuses a time under a tenth of a year.
    private static final Compounding SHORT_DISCOUNT_REFUSED = new Delegating(CompoundingMethod.PERIODIC) {
        @Override
        public double discountFactor(final double annualRate, final double years, final Frequency frequency) {
            if (years < 0.1) {
                throw new UnsupportedOperationException("no discount factor under a tenth of a year");
            }
            return CompoundingMethod.PERIODIC.discountFactor(annualRate, years, frequency);
        }

        @Override
        public double discountFactorDerivative(final double annualRate, final double years,
                final Frequency frequency) {
            return CompoundingMethod.PERIODIC.discountFactorDerivative(annualRate, years, frequency);
        }
    };


    private static CashflowSchedule bullet() {
        final List<Cashflow> cashflows = new java.util.ArrayList<>();
        LocalDate start = LocalDate.of(2025, 1, 15);
        for (int i = 0; i < 10; i++) {
            final LocalDate end = start.plusMonths(6);
            cashflows.add(new FixedCoupon(COUPON, start, end));
            start = end;
        }
        cashflows.add(new FullPrincipalPayment(start));
        return CashflowSchedule.of(cashflows, 100.0);
    }

    private static CompiledCashflows compiled(final List<EmbeddedOption> options) {
        return CompiledCashflows.compile(bullet(), SETTLE, SETTLE, options, OptionConventions.ALL_OPTIMAL,
                Scenario.empty(), Cashflow::getDate, List.of(), DayCounts.THIRTY_360_ISDA);
    }

    /// A coupon of 5 on 15 July 2026, and again each year after it without end.
    private static CompiledCashflows perpetual() {
        return perpetual(new FixedCoupon(COUPON, CYCLE.start(), CYCLE.end()), SETTLE, CYCLE, List.of());
    }

    private static CompiledCashflows perpetual(final Cashflow coupon, final LocalDate settle, final Cycle cycle,
            final List<EmbeddedOption> options) {
        return CompiledCashflows.compile(CashflowSchedule.of(List.of(coupon), 100.0), settle, settle, options,
                OptionConventions.ALL_ALWAYS, Scenario.empty(), Cashflow::getDate, List.of(),
                DayCounts.THIRTY_360_ISDA, FinalPeriodStart.ONE_PAYMENT_DATE_REMAINS, date -> 1.0, 1.0, cycle);
    }

    private static List<EmbeddedOption> callOn(final LocalDate date) {
        return List.of(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(date, 0), false));
    }

    @Test
    @DisplayName("a perpetual stream is called on its last scheduled date, though its last payment is made before that")
    void perpetualCalledAfterItsLastPayment() {
        final Cashflow early = new FixedCoupon(COUPON, CYCLE.start(), CYCLE.end(), CYCLE.end().minusDays(2),
                FixedCoupon.AmountRule.DAY_COUNT);
        final CompiledCashflows compiled = perpetual(early, SETTLE, CYCLE, callOn(CYCLE.end()));

        // A redemption pays the coupon scheduled on its date with it, as for a bond that ends: 105, in 494 days.
        assertThat(compiled.presentValue(compiled.yieldDiscounting(PERIODIC, PERIODIC), 0.04)).isCloseTo(
                105.0 * Math.pow(1.02, -494.0 / 180.0), within(1e-10));
        assertThat(assertThrows(IllegalArgumentException.class, () -> perpetual(early, SETTLE, CYCLE,
                callOn(CYCLE.end().plusDays(1))))).hasMessageStartingWith("options");
        // By the cycle's end, but after its coupon, when the interest accrued is the next one's, which is not given.
        final Cycle later = new Cycle(CYCLE.start(), CYCLE.end().plusMonths(1));
        assertThat(assertThrows(IllegalArgumentException.class, () -> perpetual(early, SETTLE, later,
                callOn(CYCLE.end().plusDays(1))))).hasMessageStartingWith("options");
    }

    @Test
    @DisplayName("a perpetual stream is refused where a coupon that repeats is ex-coupon at settlement")
    void perpetualExCouponInTheCycle() {
        final LocalDate date = LocalDate.of(2025, 7, 15);
        final Cashflow coupon = new FixedCoupon(COUPON, new SchedulePeriod(date.minusYears(1), date,
                date.minusYears(1), date, PeriodLength.REGULAR),
                Optional.of(date.minusDays(8)));
        final Cycle cycle = new Cycle(date.minusDays(4), date.minusDays(4).plusYears(1));

        assertThat(perpetual(coupon, date.minusDays(9), cycle, List.of()).isPerpetual()).isTrue();
        assertThat(assertThrows(IllegalArgumentException.class,
                () -> perpetual(coupon, date.minusDays(7), cycle, List.of()))).hasMessageStartingWith("settleDate");
    }

    @Test
    @DisplayName("a perpetual stream with one payment before its tail is in no final period, and is not one payment")
    void perpetualOfOnePayment() {
        final CompiledCashflows compiled = perpetual();
        final CompiledYield yield = CompiledYield.coupon(compiled, List.of(), SETTLE, OptionConventions.ALL_OPTIMAL,
                PERIODIC, PERIODIC.withCompounding(CompoundingMethod.SIMPLE));
        // 494 days on 30/360 to the first, and two half-years from each to the next.
        final double each = Math.pow(1.02, -2.0);
        final double expected = 5.0 * Math.pow(1.02, -2.0 * 494.0 / 360.0) / (1.0 - each);

        assertFalse(compiled.isMaturityOnFinalPeriod());
        assertThat(yield.presentValue(0.04)).isCloseTo(expected, within(1e-10));
        assertThat(yield.yieldFromPresentValue(expected, CONFIG, true, new Scratch())).isCloseTo(0.04, within(1e-9));
    }

    @Test
    @DisplayName("a perpetual stream has no discounting on a yield whose compounding is not geometric")
    void perpetualOnSimpleInterest() {
        final CompiledCashflows compiled = perpetual();
        final InterestRateBasis simple = PERIODIC.withCompounding(CompoundingMethod.SIMPLE);

        assertThat(assertThrows(IllegalArgumentException.class, () -> compiled.yieldDiscounting(simple, PERIODIC)))
                .hasMessageStartingWith("yieldBasis");
        // One that ends has, as before.
        assertThat(compiled(List.of()).yieldDiscounting(simple, simple)).isNotNull();
    }

    /// A compounding that passes every call to another, overriding what it is told to.
    private static class Delegating implements Compounding {

        private final Compounding inner;

        Delegating(final Compounding innerArg) {
            this.inner = innerArg;
        }

        @Override
        public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
            return inner.compoundFactor(annualRate, years, frequency);
        }

        @Override
        public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
            DIFFERENTIATED.incrementAndGet();
            return inner.compoundFactor(annualRate, years, frequency);
        }

        @Override
        public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
            return inner.impliedRate(compoundFactor, years, frequency);
        }

        @Override
        public String name() {
            return "Delegating(" + inner.name() + ")";
        }
    }

    private static double solve(final Compounding compounding, final SolverConfig config) {
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, compounding,
                Frequency.SEMIANNUAL);
        final CompiledCashflows compiled = compiled(List.of());
        final Discounting discounting = compiled.yieldDiscounting(basis, basis);
        final double target = compiled.presentValue(compiled.yieldDiscounting(PERIODIC, PERIODIC), 0.05);
        return compiled.solve(discounting, "yield", target, config, new Scratch());
    }

    /// Solves the bullet's yield on a compounding as the primitive path solves, with its method resolved.
    private static double solvePrimitive(final Compounding compounding, final SolverMethod method) {
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, compounding,
                Frequency.SEMIANNUAL);
        final CompiledCashflows compiled = compiled(List.of());
        final double target = compiled.presentValue(compiled.yieldDiscounting(PERIODIC, PERIODIC), 0.05);
        return compiled.solve(compiled.yieldDiscounting(basis, basis), "yield", target, CONFIG, method,
                new Scratch());
    }

    @Test
    @DisplayName("without the closed form, calc solves by Newton on DerivativeStructure, the primitive path by BRENT")
    void noDerivative() {
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, NO_DERIVATIVE,
                Frequency.SEMIANNUAL);
        assertFalse(compiled(List.of()).yieldDiscounting(basis, basis).hasDerivative());
        assertTrue(compiled(List.of()).yieldDiscounting(PERIODIC, PERIODIC).hasDerivative());
        final double newton = solve(CompoundingMethod.PERIODIC, CONFIG);
        assertThat(newton).isCloseTo(0.05, within(1e-11));
        // calc's solve, a method named or not: Newton, its derivative from DerivativeStructure (the user's decision on
        // #70), so the compounding's DerivativeStructure factor is called.
        final SolverConfig newtonNamed = new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-12, 1e-8, 200, -0.5,
                1.0);
        for (final SolverConfig config : List.of(CONFIG, newtonNamed)) {
            DIFFERENTIATED.set(0);
            assertThat(solve(NO_DERIVATIVE, config)).isCloseTo(newton, within(1e-11));
            assertThat(DIFFERENTIATED.get()).isPositive();
        }
        // The primitive path's: BRENT, with no automatic differentiation (R-37).
        DIFFERENTIATED.set(0);
        assertThat(solvePrimitive(NO_DERIVATIVE, SolverMethod.NEWTON_BISECTION)).isCloseTo(newton, within(1e-11));
        assertEquals(0, DIFFERENTIATED.get());
    }

    @Test
    @DisplayName("a compounding that delegates the derivative to one without it falls back on each path")
    void delegatingDerivativeFallsBack() {
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, DELEGATES_TO_NONE,
                Frequency.SEMIANNUAL);
        assertTrue(compiled(List.of()).yieldDiscounting(basis, basis).hasDerivative());
        DIFFERENTIATED.set(0);
        assertThat(solve(DELEGATES_TO_NONE, CONFIG)).isCloseTo(0.05, within(1e-11));
        assertThat(DIFFERENTIATED.get()).isPositive();
        DIFFERENTIATED.set(0);
        assertThat(solvePrimitive(DELEGATES_TO_NONE, SolverMethod.NEWTON_BISECTION)).isCloseTo(0.05, within(1e-11));
        assertEquals(0, DIFFERENTIATED.get());
    }

    @Test
    @DisplayName("a compounding that refuses a rate of zero prices at 5% and solves, never asked at zero")
    void refusesZero() {
        assertThat(solve(REFUSES_ZERO, CONFIG)).isCloseTo(0.05, within(1e-11));
    }

    @Test
    @DisplayName("a refusal of the value propagates from the solve, the curve derivative's own arithmetic included")
    void valueRefusalPropagates() {
        // On the yield, settled 25 June 2025, the coupon of 15 July is 20/360 = 0.056 of a year away, which the
        // factor refuses: the value's own refusal, from the solve's first evaluation, propagates.
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, SHORT_DISCOUNT_REFUSED,
                Frequency.SEMIANNUAL);
        final LocalDate late = LocalDate.of(2025, 6, 25);
        final CompiledCashflows compiled = CompiledCashflows.compile(bullet(), late, late, List.of(),
                OptionConventions.ALL_NEVER, Scenario.empty(), Cashflow::getDate, List.of(),
                DayCounts.THIRTY_360_ISDA);
        assertThrows(UnsupportedOperationException.class, () -> compiled.solve(
                compiled.yieldDiscounting(basis, basis), "yield", 100.0, CONFIG, new Scratch()));

        // On a curve whose date is 20 days before settlement, the value takes the compound factor to settlement and
        // discount factors over half a year and more, all allowed; only the derivative takes the discount factor to
        // settlement, 20/360 of a year away, which is refused. The refusal is the value's, so it propagates.
        final ZeroRateCurve curve = new ZeroRateCurve.Builder()
                .setBaseDate(SETTLE.minusDays(20))
                .setBasis(basis)
                .addPoint(0.5, 0.04)
                .addPoint(10.0, 0.04)
                .build();
        final CompiledCashflows onCurve = compiled(List.of());
        final Discounting discounting = onCurve.curveDiscounting(curve);
        final double target = onCurve.presentValue(discounting, 0.01);
        assertThrows(UnsupportedOperationException.class,
                () -> onCurve.solve(discounting, "z-spread", target, CONFIG, new Scratch()));
    }

    @Test
    @DisplayName("the curve's discounting is ZeroRateCurve's, its derivative a central difference's")
    void curveDiscounting() {
        for (final LocalDate base : List.of(SETTLE, SETTLE.minusDays(40))) {
            final ZeroRateCurve curve = new ZeroRateCurve.Builder()
                    .setBaseDate(base)
                    .setBasis(PERIODIC)
                    .addPoint(0.5, 0.03)
                    .addPoint(10.0, 0.05)
                    .build();
            final CompiledCashflows compiled = compiled(List.of());
            final Discounting discounting = compiled.curveDiscounting(curve);
            final double spread = 0.0125;
            final double h = 1e-6;
            for (int slot = 0; slot < compiled.getSlotCount(); slot++) {
                final LocalDate date = compiled.getSlotDate(slot);
                assertEquals(curve.discountFactor(SETTLE, date, spread),
                        discounting.discountFactor(slot, false, spread));
                assertEquals(curve.discountFactor(SETTLE, date, spread),
                        discounting.discountFactor(slot, true, spread));
                final double central = (discounting.discountFactor(slot, false, spread + h)
                        - discounting.discountFactor(slot, false, spread - h)) / (2.0 * h);
                assertEquals(central, discounting.discountFactorDerivative(slot, false, spread), 1e-8);
                assertEquals(CashflowZSpreadCalculations.discountFactor(curve, SETTLE, date,
                        new DSFactory(1, 1).variable(0, spread))
                        .getPartialDerivative(1), discounting.discountFactor(slot, false,
                        new DSFactory(1, 1).variable(0, spread)).getPartialDerivative(1), 1e-12);
            }
        }
    }

    /// A basis of the caller's own that overrides the compound factor between two dates alone: 1% more.
    private static final class DatedBasis extends InterestRateBasis {

        DatedBasis() {
            super(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
        }

        @Override
        public double compoundFactor(final double annualRate, final LocalDate currentDate,
                final LocalDate futureDate) {
            return 1.01 * super.compoundFactor(annualRate, currentDate, futureDate);
        }
    }

    @Test
    @DisplayName("the curve's factor to settlement is the dated overload's, as ZeroRateCurve's, for a caller's basis")
    void datedCompoundFactor() {
        final ZeroRateCurve curve = new ZeroRateCurve.Builder()
                .setBaseDate(SETTLE.minusDays(40))
                .setBasis(new DatedBasis())
                .addPoint(0.5, 0.03)
                .addPoint(10.0, 0.05)
                .build();
        final CompiledCashflows compiled = compiled(List.of());
        final Discounting discounting = compiled.curveDiscounting(curve);
        for (int slot = 0; slot < compiled.getSlotCount(); slot++) {
            assertEquals(curve.discountFactor(SETTLE, compiled.getSlotDate(slot), 0.01),
                    discounting.discountFactor(slot, false, 0.01));
        }
        // Its slope would be for another function: calc's solve differentiates, the primitive path's takes BRENT.
        assertFalse(discounting.hasDerivative());
        assertTrue(compiled.curveDiscounting(new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(
                new DatedBasis()).addPoint(0.5, 0.03).addPoint(10.0, 0.05).build()).hasDerivative());
        final double target = compiled.presentValue(discounting, 0.01);
        assertThat(compiled.solve(discounting, "z-spread", target, CONFIG, new Scratch()))
                .isCloseTo(0.01, within(1e-11));
        assertThat(compiled.solve(discounting, "z-spread", target, CONFIG, SolverMethod.NEWTON_BISECTION,
                new Scratch())).isCloseTo(0.01, within(1e-11));
    }

    @Test
    @DisplayName("the date of an exercise skipped for want of notional is never asked of the curve")
    void skippedExerciseNotAsked() {
        // The principal is paid on C2, the coupon of C1 to C2 only on C4, so a call on C3 is in the walk with no
        // notional left, and skipped.
        final LocalDate c1 = LocalDate.of(2025, 7, 15);
        final LocalDate c2 = LocalDate.of(2026, 1, 15);
        final LocalDate c3 = LocalDate.of(2026, 7, 15);
        final LocalDate c4 = LocalDate.of(2027, 1, 15);
        final CashflowSchedule cashflows = CashflowSchedule.of(List.of(
                new FixedCoupon(COUPON, LocalDate.of(2025, 1, 15), c1),
                new FixedCoupon(COUPON, new SchedulePeriod(c1, c2, c1, c4, c1, c2, PeriodLength.REGULAR)),
                new FullPrincipalPayment(c2)), 100.0);
        final List<EmbeddedOption> call = List.of(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(c3, 0),
                false));
        final Curve rates = new DiscreteCurve.Builder().addPoint(0.5, 0.03).addPoint(10.0, 0.05).build();
        final ZeroRateCurve curve = new ZeroRateCurve(rates, PERIODIC, SETTLE.minusDays(40)) {
            @Override
            public double getAtDate(final LocalDate date) {
                if (date.isEqual(c3)) {
                    throw new IllegalStateException("no rate on " + date);
                }
                return super.getAtDate(date);
            }
        };
        final CompiledCashflows compiled = CompiledCashflows.compile(cashflows, SETTLE, SETTLE, call,
                OptionConventions.ALL_OPTIMAL, Scenario.empty(), Cashflow::getDate, List.of(),
                DayCounts.THIRTY_360_ISDA);
        assertEquals(1, compiled.getExerciseCount());
        final PVAnalysis<Double> expected = LegacyPresentValueWalk.presentValueFromCashflows(cashflows, SETTLE,
                SETTLE, call, OptionConventions.ALL_OPTIMAL, Scenario.empty(),
                (from, to) -> curve.discountFactor(from, to, 0.01), (from, to) -> curve.discountFactor(from, to, 0.01),
                Cashflow::getDate, DayCounts.THIRTY_360_ISDA);
        assertEquals(expected.getPresentValue(), compiled.presentValue(compiled.curveDiscounting(curve), 0.01));
    }

    @Test
    @DisplayName("an exercise date the life's day count refuses fails only where the option is exercised")
    void exerciseLifeRefusal() {
        final LocalDate offCycle = LocalDate.of(2026, 3, 10);
        final DayCount refusesOffCycle = new DayCount() {
            @Override
            public String name() {
                return "30/360 but " + offCycle;
            }

            @Override
            public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
                return DayCounts.THIRTY_360_ISDA.daysBetween(firstDate, secondDate);
            }

            @Override
            public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
                if (secondDate.isEqual(offCycle)) {
                    throw new IllegalStateException("no year fraction to " + secondDate);
                }
                return DayCounts.THIRTY_360_ISDA.yearFraction(firstDate, secondDate);
            }

            @Override
            public double yearFraction(final LocalDate firstDate, final LocalDate secondDate,
                    final LocalDate refPeriodStart, final LocalDate refPeriodEnd) {
                return yearFraction(firstDate, secondDate);
            }
        };
        for (final double price : new double[] {200.0, 50.0}) {
            final CompiledCashflows compiled = CompiledCashflows.compile(bullet(), SETTLE, SETTLE,
                    List.of(new EmbeddedFullCallOption(price, new EuropeanOptionStyle(offCycle, 0), false)),
                    OptionConventions.ALL_OPTIMAL, Scenario.empty(), Cashflow::getDate, List.of(), refusesOffCycle);
            final Discounting discounting = compiled.yieldDiscounting(PERIODIC, PERIODIC);
            if (price > 100.0) {
                // Out of the money: never exercised, its date never asked.
                assertThat(compiled.analysis(discounting, 0.05).getAverageLife()).isPositive();
            } else {
                assertThrows(IllegalStateException.class, () -> compiled.analysis(discounting, 0.05));
            }
        }
    }

    @Test
    @DisplayName("a basis the walk never uses for a slot cannot fail it; one it uses throws its day count's refusal")
    void unusedBasisRefusal() {
        final InterestRateBasis refusing = new InterestRateBasis(REFUSES_AFTER_2028, CompoundingMethod.SIMPLE,
                Frequency.SEMIANNUAL);
        // Settled 1 March 2025, no stream's final period holds settlement: the final-period basis is not used.
        final CompiledCashflows compiled = compiled(List.of());
        assertEquals(compiled.presentValue(compiled.yieldDiscounting(PERIODIC, PERIODIC), 0.05),
                compiled.presentValue(compiled.yieldDiscounting(PERIODIC, refusing), 0.05));
        // On the bond's basis every slot is used, and the refusal of 2029's and 2030's is thrown.
        final Discounting used = compiled.yieldDiscounting(refusing, PERIODIC);
        assertThrows(IllegalStateException.class, () -> compiled.presentValue(used, 0.05));
    }

    @Test
    @DisplayName("a zero's closed-form yield needs no life, so a day count refusing its payment date is not asked")
    void closedFormNeedsNoLife() {
        final InterestRateBasis basis = new InterestRateBasis(REFUSES_AFTER_2028, CompoundingMethod.PERIODIC,
                Frequency.SEMIANNUAL);
        // Scheduled on 31 December 2028, discounted to that date, and paid on 2 January 2029, which the day count
        // refuses: only the analysis's life asks for it.
        final com.soliscode.quant.cashflows.PrincipalPayment redemption = new FullPrincipalPayment(
                LocalDate.of(2029, 1, 2), LocalDate.of(2028, 12, 31));
        final double yield = DiscountBondYieldCalculations.yieldFromPresentValue(redemption,
                Cashflow::getScheduledDate, 100.0, 90.0, basis, SETTLE, SETTLE, List.of(), List.of(),
                OptionConventions.ALL_NEVER, CONFIG);
        // The closed form: the basis's implied rate of 100 over 90 to the scheduled date.
        assertEquals(basis.impliedRate(100.0 / 90.0, SETTLE, LocalDate.of(2028, 12, 31)), yield);
        // The analysis of the same walk, which `DiscountBondYieldCalculations`' yield analysis took until #74.
        final CompiledYield walk = CompiledYield.discountBond(CompiledCashflows.compileDiscountBond(
                LocalDate.of(2028, 12, 31), LocalDate.of(2029, 1, 2), LocalDate.of(2028, 12, 31), 100.0, 100.0, SETTLE,
                SETTLE, List.of(), List.of(), OptionConventions.ALL_NEVER, basis.getDayCount(), Scenario.empty()),
                LocalDate.of(2028, 12, 31), LocalDate.of(2028, 12, 31), 100.0, basis, basis);
        assertThrows(IllegalStateException.class, () -> walk.getCompiled().analysis(walk.getDiscounting(), yield));
    }

    @Test
    @DisplayName("a function discounting has no derivative and no DerivativeStructure form")
    void functionDiscounting() {
        final CompiledCashflows compiled = compiled(List.of());
        final Discounting discounting = compiled.functionDiscounting((from, to) -> 0.5, (from, to) -> 0.25);
        assertFalse(discounting.hasDerivative());
        assertEquals(0.5, discounting.discountFactor(0, false, 0.0));
        assertEquals(0.25, discounting.discountFactor(0, true, 0.0));
        assertThrows(UnsupportedOperationException.class, () -> discounting.discountFactorDerivative(0, false, 0.0));
        assertThrows(UnsupportedOperationException.class,
                () -> discounting.discountFactor(0, false, new DSFactory(1, 1).variable(0, 0.0)));
        assertThrows(UnsupportedOperationException.class,
                () -> compiled.presentValue(discounting, 0.0, new double[1]));
        // calc's solve takes BRENT for it, having nothing to differentiate, where Newton through DerivativeStructure
        // would throw. Its value does not depend on the variable: at its own value the residual is zero throughout,
        // and the solve returns a point of the bracket.
        final double everywhere = compiled.presentValue(discounting, 0.0);
        assertThat(compiled.solve(discounting, "x", everywhere, CONFIG, new Scratch())).isBetween(-0.5, 1.0);
    }

    @Test
    @DisplayName("a solve by BRENT, named by the configuration, finds Newton's root")
    void brentNamed() {
        final SolverConfig brent = new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-8, 200, -0.5, 1.0);
        assertThat(solve(CompoundingMethod.PERIODIC, brent)).isCloseTo(solve(CompoundingMethod.PERIODIC, CONFIG),
                within(1e-11));
    }

    @Test
    @DisplayName("a solve's scratch is in use only during the solve, and a solve that does not converge says so")
    void scratch() {
        final Scratch scratch = new Scratch();
        assertFalse(scratch.isInUse());
        final CompiledCashflows compiled = compiled(List.of());
        final Discounting discounting = compiled.yieldDiscounting(PERIODIC, PERIODIC);
        compiled.solve(discounting, "yield", 100.0, CONFIG, scratch);
        assertFalse(scratch.isInUse());
        assertThrows(SolverException.class, () -> compiled.solve(discounting, "yield", 1e6, CONFIG, scratch));
        assertFalse(scratch.isInUse());
        assertThrows(NullPointerException.class, () -> scratch.value(0.05));
    }

    @Test
    @DisplayName("nothing left to walk is a value of zero at settlement, with no derivative")
    void settled() {
        final LocalDate late = LocalDate.of(2031, 1, 1);
        final List<EmbeddedOption> call = List.of(new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(LocalDate.of(2027, 1, 15), 0), false));
        final CompiledCashflows compiled = CompiledCashflows.compile(bullet(), SETTLE, late, call,
                OptionConventions.ALL_OPTIMAL, Scenario.empty(), Cashflow::getDate, List.of(),
                DayCounts.THIRTY_360_ISDA);
        final Discounting discounting = compiled.yieldDiscounting(PERIODIC, PERIODIC);
        final double[] derivative = {Double.NaN};
        assertEquals(0.0, compiled.presentValue(discounting, 0.05, derivative));
        assertEquals(0.0, derivative[0]);
        final PVAnalysis<Double> analysis = compiled.analysis(discounting, 0.05);
        assertEquals(late, analysis.getRedemptionDate());
        assertEquals(0.0, analysis.getRedemptionPrice());
        assertEquals(0.0, analysis.getAverageLife());
        assertEquals(0, compiled.getCashflowCount());
        assertEquals(0, compiled.getExerciseCount());
        assertEquals(late, compiled.getSettleDate());
    }

    @Test
    @DisplayName("a constant discounting values the walk's amounts on one stream")
    void constantDiscounting() {
        final CompiledCashflows compiled = compiled(List.of());
        final double amounts = compiled.presentValue(CompiledCashflows.constantDiscounting(1.0, 0.0), 0.0);
        // Ten coupons of 2.5 and the redemption of 100, none on the final stream from this settlement.
        assertEquals(125.0, amounts, 1e-12);
        assertEquals(0.0, compiled.presentValue(CompiledCashflows.constantDiscounting(0.0, 1.0), 0.0));
        assertFalse(CompiledCashflows.constantDiscounting(1.0, 1.0).hasDerivative());
        assertFalse(compiled.isMaturityOnFinalPeriod());
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY})
    @DisplayName("a notional scale that is not positive and finite is refused, naming it")
    void notionalScaleRefused(final double scale) {
        final var error = assertThrows(IllegalArgumentException.class, () -> CompiledCashflows.compileDiscountBond(
                SETTLE.plusYears(1), SETTLE.plusYears(1), SETTLE.plusYears(1), 100.0, 100.0, SETTLE, SETTLE, List.of(),
                List.of(), OptionConventions.ALL_OPTIMAL, DayCounts.ACTUAL_365_FIXED, Scenario.empty(), date -> 1.0,
                scale));
        assertTrue(error.getMessage().startsWith("notionalScale"));
    }
}
