/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.calc.CompiledCashflows.Discounting;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FloatingCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The compiled walk ([CompiledCashflows]) against the walks it replaces, kept as they were on `main` before #70
/// ([LegacyPresentValueWalk], [LegacyDiscountBondWalk]): every field of the analysis, bit for bit (F-001 design
/// section 14.1). The figures are not this test's own; the reference walks are, and they were checked against
/// independent figures by F-006's and F-007's tests.
///
/// The bond is `CashflowPresentValueOptionsTest`'s: 5% semiannual coupons on 100 from 15 January 2025 to 15 January
/// 2027, on 30/360. Its yield basis is periodic with a simple final-period basis, so that a stream whose final period
/// holds settlement is discounted on a basis of its own, and an exercise can switch the walk between them.
@DisplayName("The compiled walk against the walks it replaces")
class CompiledWalkEquivalenceTest {

    private static final InterestRateBasis PERIODIC = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final InterestRateBasis FINAL = PERIODIC.withCompounding(CompoundingMethod.SIMPLE);
    private static final InterestRateBasis YIELD_BASIS = PERIODIC.withFinalPeriodBasis(FINAL);
    private static final FixedRate COUPON = new FixedRate(0.05, FINAL);

    private static final LocalDate C0 = LocalDate.of(2025, 1, 15);
    private static final LocalDate C1 = LocalDate.of(2025, 7, 15);
    private static final LocalDate C2 = LocalDate.of(2026, 1, 15);
    private static final LocalDate C3 = LocalDate.of(2026, 7, 15);
    private static final LocalDate C4 = LocalDate.of(2027, 1, 15);

    private static final String BENCHMARK_KEY = "T-0070 Benchmark";
    private static final Symbol<RatePath> BENCHMARK = Symbol.of(BENCHMARK_KEY, RatePath.class);
    private static final Scenario FLOATING = Scenario.empty()
            .overrideFactor(BENCHMARK, new ConstantRatePath(0.03, InterestRateBases.DEFAULT, 0.5));

    private static final List<OptionConvention> CONVENTIONS = List.of(OptionConventions.ALL_NEVER,
            OptionConventions.ALL_OPTIMAL, OptionConventions.ALL_ALWAYS, OptionConventions.FIRST_CALL,
            OptionConventions.FIRST_PUT, OptionConventions.ONLY_OPTIMAL_CALLS);
    private static final List<LocalDate> SETTLES = List.of(LocalDate.of(2025, 3, 1), C2,
            LocalDate.of(2026, 9, 1));
    private static final double[] YIELDS = {-0.02, 0.01, 0.05, 0.12};

    private static CashflowSchedule bullet() {
        return CashflowSchedule.of(List.of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new FixedCoupon(COUPON, C2, C3), new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    private static CashflowSchedule amortizer() {
        return CashflowSchedule.of(List.of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new PartialPrincipalPayment(C2, 40.0), new FixedCoupon(COUPON, C2, C3),
                new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    private static CashflowSchedule floatingLast() {
        final FloatingRate rate = new FloatingRate(BENCHMARK_KEY, 1.0, 0.01, InterestRateBases.DEFAULT,
                Frequency.SEMIANNUAL, Optional.empty(), Optional.empty());
        final List<Cashflow> cashflows = new ArrayList<>(List.of(new FixedCoupon(COUPON, C0, C1),
                new FixedCoupon(COUPON, C1, C2), new FixedCoupon(COUPON, C2, C3),
                new FloatingCoupon(rate, new SchedulePeriod(C3, C4, C3, C4, PeriodLength.REGULAR)),
                new FullPrincipalPayment(C4)));
        return CashflowSchedule.of(cashflows, 100.0);
    }

    private static List<EmbeddedOption> options() {
        return List.of(
                new EmbeddedFullCallOption(101.0, new AmericanOptionStyle(C1, C3, 0), false),
                new EmbeddedPutOption(99.0, new EuropeanOptionStyle(C2, 0), false),
                new EmbeddedPartialCallOption(100.0, 30.0, new BermudanOptionStyle(List.of(C2, C3), 0), false));
    }

    static Stream<Arguments> cases() {
        final List<Arguments> cases = new ArrayList<>();
        final List<Object[]> schedules = List.of(new Object[] {"bullet", bullet(), Scenario.empty()},
                new Object[] {"amortizer", amortizer(), Scenario.empty()},
                new Object[] {"floating last coupon", floatingLast(), FLOATING});
        for (final Object[] schedule : schedules) {
            for (final OptionConvention convention : CONVENTIONS) {
                for (final LocalDate settle : SETTLES) {
                    cases.add(Arguments.of(schedule[0], schedule[1], schedule[2], convention, settle));
                }
            }
        }
        return cases.stream();
    }

    private static void assertSame(final PVAnalysis<Double> expected, final PVAnalysis<Double> actual) {
        assertEquals(expected.getPresentValue(), actual.getPresentValue(), "present value");
        assertEquals(expected.getRedemptionDate(), actual.getRedemptionDate(), "redemption date");
        assertEquals(expected.getRedemptionPrice(), actual.getRedemptionPrice(), "redemption price");
        assertEquals(expected.getAverageLife(), actual.getAverageLife(), "average life");
    }

    private static PVAnalysis<Double> legacy(final CashflowSchedule cashflows, final Scenario scenario,
            final OptionConvention convention, final LocalDate settle, final double yield,
            final Function<Cashflow, LocalDate> discountTo) {
        return LegacyPresentValueWalk.presentValueFromCashflows(cashflows, settle, settle, options(), convention,
                scenario, (from, to) -> PERIODIC.discountFactor(yield, from, to),
                (from, to) -> FINAL.discountFactor(yield, from, to), discountTo, PERIODIC.getDayCount());
    }

    private static CompiledCashflows compiled(final CashflowSchedule cashflows, final Scenario scenario,
            final OptionConvention convention, final LocalDate settle, final Function<Cashflow, LocalDate> discountTo) {
        return CompiledCashflows.compile(cashflows, settle, settle, options(), convention, scenario, discountTo,
                List.of(), PERIODIC.getDayCount());
    }

    @ParameterizedTest(name = "{0}, {3}, settled {4}")
    @MethodSource("cases")
    @DisplayName("a schedule's walk, on the yield's discounting and on its functions, is the walk it replaces")
    void scheduleWalk(final String name, final CashflowSchedule cashflows, final Scenario scenario,
            final OptionConvention convention, final LocalDate settle) {
        for (final Function<Cashflow, LocalDate> discountTo : List.<Function<Cashflow, LocalDate>>of(
                Cashflow::getDate, Cashflow::getScheduledDate)) {
            final CompiledCashflows compiled = compiled(cashflows, scenario, convention, settle, discountTo);
            final Discounting discounting = compiled.yieldDiscounting(PERIODIC, FINAL);
            for (final double yield : YIELDS) {
                final PVAnalysis<Double> expected = legacy(cashflows, scenario, convention, settle, yield,
                        discountTo);
                assertSame(expected, compiled.analysis(discounting, yield));
                assertEquals(expected.getPresentValue(), compiled.presentValue(discounting, yield));
                assertSame(expected, CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, settle,
                        settle, options(), convention, scenario,
                        (from, to) -> PERIODIC.discountFactor(yield, from, to),
                        (from, to) -> FINAL.discountFactor(yield, from, to), discountTo, PERIODIC.getDayCount()));
            }
        }
    }

    @ParameterizedTest(name = "{0}, {3}, settled {4}")
    @MethodSource("cases")
    @DisplayName("an analysis's derivatives are the old DerivativeStructure walk's, and its value the double walk's")
    void derivativeWalk(final String name, final CashflowSchedule cashflows, final Scenario scenario,
            final OptionConvention convention, final LocalDate settle) {
        final CompiledCashflows compiled = compiled(cashflows, scenario, convention, settle, Cashflow::getDate);
        final Discounting discounting = compiled.yieldDiscounting(PERIODIC, FINAL);
        final DSFactory factory = new DSFactory(1, 2);
        for (final double yield : YIELDS) {
            final DerivativeStructure y = factory.variable(0, yield);
            final PVAnalysis<DerivativeStructure> expected = LegacyPresentValueWalk.presentValueFromCashflows(
                    cashflows, settle, settle, options(), convention, scenario, factory.constant(0.0),
                    (from, to) -> PERIODIC.discountFactor(y, from, to), (from, to) -> FINAL.discountFactor(y, from, to),
                    Cashflow::getDate, PERIODIC.getDayCount());
            final PVAnalysis<DerivativeStructure> actual = compiled.derivativeAnalysis(discounting, y);
            assertEquals(compiled.presentValue(discounting, yield), actual.getPresentValue().getValue());
            // The two sum the same terms in another order: a few ulps of the largest term, 1e-12 relative.
            final double scale = Math.max(1.0, Math.abs(expected.getPresentValue().getPartialDerivative(1)));
            assertEquals(expected.getPresentValue().getPartialDerivative(1),
                    actual.getPresentValue().getPartialDerivative(1), 1e-12 * scale, "first derivative");
            final double scale2 = Math.max(1.0, Math.abs(expected.getPresentValue().getPartialDerivative(2)));
            assertEquals(expected.getPresentValue().getPartialDerivative(2),
                    actual.getPresentValue().getPartialDerivative(2), 1e-12 * scale2, "second derivative");
            assertEquals(expected.getRedemptionDate(), actual.getRedemptionDate());
            assertEquals(expected.getAverageLife(), actual.getAverageLife());
        }
    }

    @ParameterizedTest(name = "{0}, {3}, settled {4}")
    @MethodSource("cases")
    @DisplayName("the first derivative of the primitive pass is a central difference's, and a curve's too")
    void primitiveDerivative(final String name, final CashflowSchedule cashflows, final Scenario scenario,
            final OptionConvention convention, final LocalDate settle) {
        final CompiledCashflows compiled = compiled(cashflows, scenario, convention, settle, Cashflow::getDate);
        final Discounting discounting = compiled.yieldDiscounting(PERIODIC, FINAL);
        final double[] derivative = new double[1];
        // Away from the exercise kinks the walk is smooth: h = 1e-6, truncation O(h^2 t^2) and rounding
        // eps * PV / h, each under 1e-6 relative (F-001 design section 17).
        final double h = 1e-6;
        for (final double yield : YIELDS) {
            final double value = compiled.presentValue(discounting, yield, derivative);
            assertEquals(compiled.presentValue(discounting, yield), value);
            final double up = compiled.presentValue(discounting, yield + h);
            final double down = compiled.presentValue(discounting, yield - h);
            if (sameDecisions(compiled, discounting, yield, h)) {
                final double central = (up - down) / (2.0 * h);
                assertEquals(central, derivative[0], 1e-6 * Math.max(1.0, Math.abs(central)));
            }
        }
    }

    /// Whether the walk makes the same exercise decisions across ±h: its weights do not change.
    private static boolean sameDecisions(final CompiledCashflows compiled, final Discounting discounting,
            final double x, final double h) {
        final double[][] at = compiled.weights(discounting, x);
        final double[][] up = compiled.weights(discounting, x + h);
        final double[][] down = compiled.weights(discounting, x - h);
        return java.util.Arrays.deepEquals(at, up) && java.util.Arrays.deepEquals(at, down);
    }

    @Test
    @DisplayName("an analysis at a DerivativeStructure of order 3 agrees with order 2 and with differences")
    void thirdOrder() {
        final CompiledCashflows compiled = compiled(bullet(), Scenario.empty(), OptionConventions.ALL_NEVER,
                LocalDate.of(2025, 3, 1), Cashflow::getDate);
        final Discounting discounting = compiled.yieldDiscounting(PERIODIC, FINAL);
        final double yield = 0.05;
        final DerivativeStructure third = compiled.derivativeAnalysis(discounting,
                new DSFactory(1, 3).variable(0, yield)).getPresentValue();
        final DerivativeStructure second = compiled.derivativeAnalysis(discounting,
                new DSFactory(1, 2).variable(0, yield)).getPresentValue();
        assertEquals(second.getValue(), third.getValue());
        assertEquals(second.getPartialDerivative(1), third.getPartialDerivative(1), 1e-12 * 200.0);
        assertEquals(second.getPartialDerivative(2), third.getPartialDerivative(2), 1e-12 * 600.0);
        // The third derivative against a central difference of the second: h = 1e-4, truncation h^2 t^2 / 6 of
        // about 1e-8 relative, rounding of the second derivatives' last places over h well under 1e-6.
        final double h = 1e-4;
        final double up = compiled.derivativeAnalysis(discounting, new DSFactory(1, 2).variable(0, yield + h))
                .getPresentValue().getPartialDerivative(2);
        final double down = compiled.derivativeAnalysis(discounting, new DSFactory(1, 2).variable(0, yield - h))
                .getPresentValue().getPartialDerivative(2);
        final double central = (up - down) / (2.0 * h);
        assertEquals(central, third.getPartialDerivative(3), 1e-6 * Math.abs(central));
    }

    static Stream<Arguments> zeroCases() {
        final List<Arguments> cases = new ArrayList<>();
        final List<LocalDate> periodDates = List.of(C0, C1, C2, C3, C4);
        for (final OptionConvention convention : CONVENTIONS) {
            for (final LocalDate settle : List.of(LocalDate.of(2025, 3, 1), LocalDate.of(2026, 9, 1), C4,
                    LocalDate.of(2027, 2, 1))) {
                cases.add(Arguments.of(convention, settle, periodDates));
                cases.add(Arguments.of(convention, settle, List.of()));
            }
        }
        return cases.stream();
    }

    @ParameterizedTest(name = "{0}, settled {1}, period dates {2}")
    @MethodSource("zeroCases")
    @DisplayName("a discount bond's walk is the discount bond's walk it replaces")
    void discountBondWalk(final OptionConvention convention, final LocalDate settle,
            final List<LocalDate> periodDates) {
        final LocalDate paid = LocalDate.of(2027, 1, 18);
        final List<EmbeddedOption> options = List.of(
                new EmbeddedFullCallOption(100.5, new BermudanOptionStyle(List.of(C2, C3), 0), false),
                new EmbeddedPartialCallOption(100.0, 25.0, new EuropeanOptionStyle(C1, 0), false));
        final CompiledCashflows compiled = CompiledCashflows.compileDiscountBond(C4, paid, C4, 1000.0, 1000.0, settle,
                settle, periodDates, options, convention, PERIODIC.getDayCount(), Scenario.empty());
        final Discounting discounting = compiled.yieldDiscounting(PERIODIC, FINAL);
        for (final double yield : YIELDS) {
            final PVAnalysis<Double> expected = LegacyDiscountBondWalk.presentValue(Algebras.DOUBLE, 0.0,
                    new LegacyDiscountBondWalk.Redemption(C4, paid, C4), 1000.0, yield, PERIODIC, FINAL, settle,
                    settle, periodDates, options, convention);
            assertSame(expected, compiled.analysis(discounting, yield));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("conventions")
    @DisplayName("a discount bond of no notional exercises a full call as the walk it replaces did")
    void zeroNotional(final OptionConvention convention) {
        final LocalDate settle = LocalDate.of(2025, 3, 1);
        final List<EmbeddedOption> options = List.of(
                new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(C2, 0), false));
        final CompiledCashflows compiled = CompiledCashflows.compileDiscountBond(C4, C4, C4, 0.0, 0.0, settle, settle,
                List.of(), options, convention, PERIODIC.getDayCount(), Scenario.empty());
        final Discounting discounting = compiled.yieldDiscounting(PERIODIC, FINAL);
        for (final double yield : YIELDS) {
            final PVAnalysis<Double> expected = LegacyDiscountBondWalk.presentValue(Algebras.DOUBLE, 0.0,
                    new LegacyDiscountBondWalk.Redemption(C4, C4, C4), 0.0, yield, PERIODIC, FINAL, settle, settle,
                    List.of(), options, convention);
            // A call's cash flow on no notional is the option's own 0/0, in the walk replaced too: the walk adds none.
            assertSame(expected, compiled.analysis(discounting, yield));
        }
    }

    static Stream<OptionConvention> conventions() {
        return CONVENTIONS.stream();
    }
}
