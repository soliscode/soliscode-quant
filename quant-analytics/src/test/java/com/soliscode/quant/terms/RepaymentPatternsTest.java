/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Measures;

import static com.soliscode.quant.terms.TestLegs.fixed;
import static com.soliscode.quant.terms.TestLegs.leg;
import static com.soliscode.quant.terms.TestLegs.months;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// The patterns a notional is repaid in, on a leg of five annual coupons of 5% on 30/360 (F-002 requirement R-19). Each
/// figure is worked by hand from the terms, but for the level payment, which is the annuity formula's.
@DisplayName("The patterns a notional is repaid in")
class RepaymentPatternsTest {

    private static final double EXACT = 1e-12;

    private static final LocalDate START = LocalDate.of(2025, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2030, 1, 15);

    private static LocalDate year(final int year) {
        return LocalDate.of(year, 1, 15);
    }

    private static Leg repaid(final PrincipalTerms principal) {
        return leg(START, MATURITY, fixed(0.05).build(), months(12).build()).toBuilder().setPrincipal(principal)
                .build();
    }

    /// What is paid of a kind on each date, as the engine reads it: on the notional left before it.
    private static double[] paid(final Leg leg, final boolean interest) {
        final CashflowSchedule schedule = CashflowGenerator.generate(leg).schedule();
        return schedule.stream().filter(flow -> flow.isInterest() == interest)
                .mapToDouble(flow -> flow.getCashAmount(Scenario.empty(), before(schedule, flow))).toArray();
    }

    private static double before(final CashflowSchedule schedule, final Cashflow flow) {
        double left = schedule.getOriginalNotional();
        for (final Cashflow payment : schedule.stream().filter(Cashflow::isPrincipal)
                .filter(payment -> payment.getScheduledDate().isBefore(flow.getScheduledDate())).toList()) {
            left -= payment.getNotionalAmount(Scenario.empty(), left);
        }
        return left;
    }

    private static void refused(final Executable terms, final String name) {
        assertThat(assertThrows(IllegalArgumentException.class, terms).getMessage()).startsWith(name);
    }

    @Test
    @DisplayName("equal instalments, each coupon on the notional outstanding")
    void equalInstalments() {
        final Leg leg = repaid(new EqualInstalments(year(2026)));

        assertThat(paid(leg, false)).containsExactly(new double[] {20.0, 20.0, 20.0, 20.0, 20.0}, within(EXACT));
        assertThat(paid(leg, true)).containsExactly(new double[] {5.0, 4.0, 3.0, 2.0, 1.0}, within(EXACT));
    }

    @Test
    @DisplayName("equal instalments after some years without a repayment, or at the maturity alone")
    void equalInstalmentsLater() {
        assertThat(paid(repaid(new EqualInstalments(year(2028))), false))
                .containsExactly(new double[] {100.0 / 3, 100.0 / 3, 100.0 / 3}, within(EXACT));
        assertThat(paid(repaid(new EqualInstalments(MATURITY)), false)).containsExactly(100.0);
        final Leg zero = leg(START, MATURITY, new NoCoupon(), months(12).build());
        assertThat(paid(zero.toBuilder().setPrincipal(new EqualInstalments(MATURITY)).build(), false))
                .containsExactly(100.0);
    }

    @Test
    @DisplayName("dated repayments at prices of their own")
    void scheduled() {
        final Leg leg = repaid(new ScheduledPrincipal(List.of(new Repayment(year(2027), 40.0, 101.0),
                new Repayment(MATURITY, 60.0, 102.0))));

        assertThat(paid(leg, false)).containsExactly(new double[] {40.4, 61.2}, within(EXACT));
        assertThat(paid(leg, true)).containsExactly(new double[] {5.0, 5.0, 3.0, 3.0, 3.0}, within(EXACT));
    }

    @Test
    @DisplayName("a repayment in full before the maturity leaves the coupons after it nothing to be paid on")
    void repaidEarly() {
        assertThat(paid(repaid(new ScheduledPrincipal(List.of(new Repayment(year(2028), 100.0, 100.0)))), true))
                .containsExactly(5.0, 5.0, 5.0, 0.0, 0.0);
    }

    @Test
    @DisplayName("a sinking fund repays what is left at par at the maturity, or is whole itself")
    void sinkingFund() {
        final List<Repayment> payments = List.of(new Repayment(year(2028), 25.0, 100.0),
                new Repayment(year(2029), 25.0, 103.0));

        assertThat(paid(repaid(new SinkingFund(payments)), false))
                .containsExactly(new double[] {25.0, 25.75, 50.0}, within(EXACT));
        assertThat(paid(repaid(new SinkingFund(List.of(payments.getFirst(), new Repayment(MATURITY, 75.0, 104.0)))),
                false)).containsExactly(new double[] {25.0, 78.0}, within(EXACT));
    }

    /// 100 x 0.05/(1 - 1.05^-5) = 23.097479812826794.
    @Test
    @DisplayName("level payments are the annuity formula's")
    void levelPayments() {
        final Leg leg = repaid(new LevelPayments());
        final double[] interest = paid(leg, true);
        final double[] principal = paid(leg, false);

        double sum = 0.0;
        for (int i = 0; i < 5; i++) {
            assertThat(interest[i] + principal[i]).isCloseTo(23.097479812826794, within(1e-9));
            sum += principal[i];
        }
        assertThat(sum).isCloseTo(100.0, within(EXACT));
    }

    /// Over 100 periods at 40% the first repayment is 40 x 1.4^-100 = 1e-13, and a walk forward from the notional
    /// multiplies its rounding by as much: the last payment was 25.65. The level payment is 40/(1 - 1.4^-100) = 40.
    @Test
    @DisplayName("level payments stay level over many periods at a high rate")
    void levelPaymentsOfManyPeriods() {
        final Leg leg = leg(START, START.plusYears(100), fixed(0.4).build(), months(12).build()).toBuilder()
                .setPrincipal(new LevelPayments()).build();
        final double[] interest = paid(leg, true);
        final double[] principal = paid(leg, false);

        assertThat(principal).hasSize(100);
        for (int i = 0; i < 100; i++) {
            assertThat(interest[i] + principal[i]).isCloseTo(40.0, within(1e-9));
        }
    }

    @Test
    @DisplayName("level payments are level over a short first period, and equal at a rate of 0")
    void levelPaymentsOfOtherPeriods() {
        final Leg stub = leg(LocalDate.of(2025, 9, 15), MATURITY, fixed(0.05).build(), months(12).build()).toBuilder()
                .setPrincipal(new LevelPayments()).build();
        final double[] interest = paid(stub, true);
        final double[] principal = paid(stub, false);
        // A third of a year of interest.
        assertThat(interest[0]).isCloseTo(5.0 / 3, within(EXACT));
        for (int i = 1; i < 5; i++) {
            assertThat(interest[i] + principal[i]).isCloseTo(interest[0] + principal[0], within(1e-9));
        }

        final Leg free = leg(START, MATURITY, fixed(0.0).build(), months(12).build()).toBuilder()
                .setPrincipal(new LevelPayments()).build();
        assertThat(paid(free, false)).containsExactly(new double[] {20.0, 20.0, 20.0, 20.0, 20.0}, within(EXACT));
    }

    @Test
    @DisplayName("a negative notional is repaid by the mirror of every amount")
    void negativeNotional() {
        for (final PrincipalTerms principal : List.of(new EqualInstalments(year(2028)), new LevelPayments(),
                new SinkingFund(List.of(new Repayment(year(2028), 25.0, 101.0))),
                new ScheduledPrincipal(List.of(new Repayment(year(2028), 25.0, 101.0),
                        new Repayment(MATURITY, 75.0, 100.0))))) {
            final double[] bond = paid(repaid(principal), false);
            final double[] mirror = paid(repaid(principal).toBuilder().setNotional(-100.0).build(), false);
            for (int i = 0; i < bond.length; i++) {
                assertThat(mirror[i]).isCloseTo(-bond[i], within(EXACT));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY})
    @DisplayName("a repayment of an amount or at a price that is not one is refused")
    void repaymentRefusals(final double value) {
        refused(() -> new Repayment(MATURITY, value, 100.0), "amount");
        if (value != 0.0) {
            refused(() -> new Repayment(MATURITY, 10.0, value), "price");
        }
    }

    @Test
    @DisplayName("repayments out of order, off the schedule, or not of the notional are refused")
    void listRefusals() {
        final Repayment early = new Repayment(year(2027), 50.0, 100.0);
        final Repayment last = new Repayment(MATURITY, 40.0, 100.0);
        refused(() -> new SinkingFund(List.of()), "mandatory");
        refused(() -> new SinkingFund(List.of(last, early)), "mandatory");
        refused(() -> new ScheduledPrincipal(List.of(early, early)), "repayments");
        refused(() -> repaid(new ScheduledPrincipal(List.of(early, last))), "principal");
        refused(() -> repaid(new SinkingFund(List.of(early, last))), "principal");
        refused(() -> repaid(new SinkingFund(List.of(early, new Repayment(year(2028), 60.0, 100.0)))), "principal");
        refused(() -> repaid(new SinkingFund(List.of(new Repayment(LocalDate.of(2027, 3, 1), 5.0, 100.0)))),
                "principal");
        refused(() -> repaid(new EqualInstalments(LocalDate.of(2027, 3, 1))), "principal");
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, Double.NaN, Double.NEGATIVE_INFINITY})
    @DisplayName("the periods a pattern is given are of a notional")
    void periodsWithoutANotional(final double notional) {
        refused(() -> new PrincipalPeriods(notional, List.of(), List.of(), MATURITY, MATURITY, MATURITY), "notional");
    }

    @Test
    @DisplayName("level payments are refused without coupons, or with one that floats or changes its rate")
    void levelPaymentRefusals() {
        final Leg.Builder zero = leg(START, MATURITY, new NoCoupon(), months(12).build()).toBuilder();
        refused(() -> zero.setPrincipal(new LevelPayments()).build(), "principal");
        final Leg.Builder stepped = leg(START, MATURITY, fixed(0.05).setRates(List.of(new RateStep(START, 0.05),
                new RateStep(year(2027), 0.06))).build(), months(12).build()).toBuilder();
        refused(() -> stepped.setPrincipal(new LevelPayments()).build(), "principal");
        final Leg.Builder floating = leg(START, MATURITY, new FloatingLastCoupon(fixed(0.05).build(), "index"),
                months(12).build()).toBuilder();
        refused(() -> floating.setPrincipal(new LevelPayments()).build(), "principal");
    }

    @Test
    @DisplayName("a bond repaid before its last coupon, of nothing, redeems no more once it is repaid")
    void redemptionAfterTheLastRepayment() {
        final LocalDate repaid = LocalDate.of(2026, 7, 15);
        final Bond bond = Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setFirstSettleDate(LocalDate.of(2025, 1, 15)).setMaturityDate(LocalDate.of(2027, 1, 15))
                .setAnnualRate(0.05).setPrincipal(periods -> List.of(new FullPrincipalPayment(repaid, repaid)))
                .build();
        final Set<Measure<?>> measures = Set.of(Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE);
        final Analysis before = analyze(bond, LocalDate.of(2026, 6, 1), measures);
        final Analysis after = analyze(bond, LocalDate.of(2026, 9, 1), measures);

        assertThat(before.get(Measures.REDEMPTION_DATE)).isEqualTo(repaid);
        assertThat(before.get(Measures.REDEMPTION_PRICE)).isEqualTo(100.0);
        assertThat(after.get(Measures.REDEMPTION_DATE)).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(after.get(Measures.REDEMPTION_PRICE)).isZero();
    }

    private static Analysis analyze(final Bond bond, final LocalDate settle, final Set<Measure<?>> measures) {
        return bond.analyze(new YieldQuote(0.10, settle, settle, bond.getMarket()), measures, Scenario.empty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-03-02", "2026-11-02"})
    @DisplayName("a zero repaid in two payments at its maturity is worth what one repaid in one is")
    void zeroInTwoPayments(final LocalDate settle) {
        final Bond.Builder zero = Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setFirstSettleDate(LocalDate.of(2025, 1, 15)).setMaturityDate(LocalDate.of(2027, 1, 15))
                .setOfferingYield(0.01);
        final Bond halves = zero.copy().setPrincipal(periods -> List.of(
                new PartialPrincipalPayment(periods.redemptionPaymentDate(), periods.maturityDate(), 50.0, 50.0),
                new FullPrincipalPayment(periods.redemptionPaymentDate(), periods.maturityDate()))).build();
        final Set<Measure<?>> value = Set.of(Measures.PRESENT_VALUE);

        assertThat(analyze(halves, settle, value).get(Measures.PRESENT_VALUE)).isCloseTo(
                analyze(zero.build(), settle, value).get(Measures.PRESENT_VALUE), within(1e-12));
    }
}
