/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.terms.BulletPrincipal;
import com.soliscode.quant.terms.CouponSegment;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.NoCoupon;
import com.soliscode.quant.terms.Repayment;
import com.soliscode.quant.terms.ScheduleTerms;
import com.soliscode.quant.terms.SinkingFund;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The terms of a sinking fund's two options, and the bonds that have them (F-002 design section 7).
@DisplayName("The terms of a sinking fund's options")
class SinkingFundOptionTermsTest {

    private static final LocalDate START = LocalDate.of(2025, 1, 15);
    private static final LocalDate YEAR_2 = LocalDate.of(2027, 1, 15);
    private static final LocalDate YEAR_3 = LocalDate.of(2028, 1, 15);
    private static final LocalDate YEAR_4 = LocalDate.of(2029, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2030, 1, 15);

    private static final BondMarket MARKET = new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY).setDefaultSettlementDateOffset(0)
            .setDefaultOptionConvention(OptionConventions.ALL_OPTIMAL).build();

    /// 5% a year for five years, with a quarter repaid after the second year at par and a quarter after the fourth at
    /// 101.
    private static Bond.Builder fund() {
        return Bond.builder().setMarket(MARKET).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setCouponRate(0.05).setCouponFrequency(Frequency.ANNUAL)
                .setCouponDayCount(DayCounts.THIRTY_360_ISDA).setDateAdjustment(DateAdjustments.NONE)
                .setPrincipal(new SinkingFund(List.of(new Repayment(YEAR_2, 25.0, 100.0),
                        new Repayment(YEAR_4, 25.0, 101.0))));
    }

    private static EmbeddedSinkingOption extra(final LocalDate date, final double price) {
        return new EmbeddedSinkingOption(List.of(date), List.of(0.1), List.of(price));
    }

    private static void refused(final Executable build, final String... words) {
        assertThat(assertThrows(IllegalArgumentException.class, build).getMessage()).contains(words);
    }

    @Test
    @DisplayName("a delivery date without a repayment, or with the last one, is refused when the bond is made")
    void deliveryDates() {
        assertThat(fund().addOption(new EmbeddedDeliveryOption(List.of(YEAR_2, YEAR_4))).build().getOptions())
                .hasSize(1);
        refused(() -> fund().addOption(new EmbeddedDeliveryOption(List.of(YEAR_2, YEAR_3))).build(), "options",
                YEAR_3.toString(), YEAR_4.toString());
        refused(() -> fund().addOption(new EmbeddedDeliveryOption(List.of(MATURITY))).build(), "options",
                MATURITY.toString());
    }

    @Test
    @DisplayName("an extra payment has the price of the scheduled one on its date, and any price on another")
    void extraPaymentPrices() {
        assertThat(fund().addOption(extra(YEAR_4, 101.0)).build().getOptions()).hasSize(1);
        assertThat(fund().addOption(extra(YEAR_3, 107.0)).build().getOptions()).hasSize(1);
        refused(() -> fund().addOption(extra(YEAR_4, 100.0)).build(), "options", YEAR_4.toString());
        refused(() -> fund().setOriginalNotional(1000.0).setPrincipal(new SinkingFund(List.of(
                new Repayment(YEAR_2, 250.0, 100.0)))).addOption(extra(YEAR_2, 100.0)).build(), "options");
    }

    /// A repayment of a caller's own whose amount the market decides, and one priced by the notional left.
    private record Own(LocalDate getDate, boolean isCertain) implements PrincipalPayment {

        @Override
        public double getCashAmount(final Scenario scenario, final double notional) {
            return 10.0 * notional / 100.0;
        }

        @Override
        public double getNotionalAmount(final Scenario scenario, final double notional) {
            return 10.0;
        }

        @Override
        public boolean isFinalRedemption() {
            return false;
        }

        @Override
        public Collection<Symbol<?>> getScenarioSymbols() {
            return List.of();
        }
    }

    @Test
    @DisplayName("after an uncertain repayment, a price is checked where the notional left does not matter to it")
    void extraPaymentAfterAnUncertainOne() {
        final CashflowSchedule fixed = CashflowSchedule.of(List.of(new Own(YEAR_2, false),
                new PartialPrincipalPayment(YEAR_3, 20.0), new FullPrincipalPayment(MATURITY)), 100.0);

        refused(() -> extra(YEAR_3, 110.0).checkSchedule(fixed), "options", YEAR_3.toString());
        assertDoesNotThrow(() -> extra(YEAR_3, 100.0).checkSchedule(fixed));
        assertDoesNotThrow(() -> extra(YEAR_2, 110.0).checkSchedule(fixed));

        final CashflowSchedule byWhatIsLeft = CashflowSchedule.of(List.of(new Own(YEAR_2, false),
                new Own(YEAR_3, true), new FullPrincipalPayment(MATURITY)), 100.0);
        assertDoesNotThrow(() -> extra(YEAR_3, 110.0).checkSchedule(byWhatIsLeft));
    }

    /// Three thirds repay everything, but for their rounding, and the maturity repays nothing.
    @Test
    @DisplayName("a payment of the nothing that is left is no repayment to deliver before")
    void deliveryBeforeAPaymentOfNothing() {
        for (final double sign : new double[] {1.0, -1.0}) {
            final double third = sign * 100.0 / 3.0;
            final CashflowSchedule whole = CashflowSchedule.of(List.of(new PartialPrincipalPayment(YEAR_2, third),
                    new PartialPrincipalPayment(YEAR_3, third), new PartialPrincipalPayment(YEAR_4, third),
                    new FullPrincipalPayment(MATURITY)), sign * 100.0);

            assertDoesNotThrow(() -> new EmbeddedDeliveryOption(List.of(YEAR_2, YEAR_3)).checkSchedule(whole));
            refused(() -> new EmbeddedDeliveryOption(List.of(YEAR_4)).checkSchedule(whole), "last",
                    YEAR_4.toString());
            refused(() -> new EmbeddedDeliveryOption(List.of(MATURITY)).checkSchedule(whole), MATURITY.toString());
        }
        // What an uncertain repayment leaves is not known, so it may be met by delivery.
        final CashflowSchedule uncertain = CashflowSchedule.of(List.of(new Own(YEAR_2, false),
                new FullPrincipalPayment(MATURITY)), 100.0);
        assertDoesNotThrow(() -> new EmbeddedDeliveryOption(List.of(YEAR_2)).checkSchedule(uncertain));
    }

    /// Three thirds at 102 repay everything, but for their rounding, and the maturity repays nothing at par.
    @Test
    @DisplayName("a payment of the nothing that is left has no price for an extra payment to differ from")
    void extraPaymentWithAPaymentOfNothing() {
        final double third = 100.0 / 3.0;
        final CashflowSchedule whole = CashflowSchedule.of(List.of(
                new PartialPrincipalPayment(YEAR_2, 1.02 * third, third),
                new PartialPrincipalPayment(YEAR_3, 1.02 * third, third),
                new PartialPrincipalPayment(YEAR_4, 1.02 * third, third), new FullPrincipalPayment(MATURITY)), 100.0);

        assertDoesNotThrow(() -> extra(MATURITY, 102.0).checkSchedule(whole));
        refused(() -> extra(YEAR_4, 100.0).checkSchedule(whole), "options", YEAR_4.toString());
    }

    @Test
    @DisplayName("an empty list given to the builder is refused, and not taken for one left out")
    void emptyLists() {
        refused(() -> fund().addSinkingOption().setFraction(0.1).setPrices(List.of()).setBermudanOptionStyle()
                .addExerciseDate(YEAR_2).done().done(), "prices");
        refused(() -> fund().addSinkingOption().setFractions(List.of()).setBermudanOptionStyle()
                .addExerciseDate(YEAR_2).done().done(), "fractions");
    }

    /// 15 January 2028 is a Saturday. Where interest follows the adjusted dates, the repayment is scheduled on Monday
    /// 17 January.
    @Test
    @DisplayName("an option on a date that the adjustment moved is refused, with the date to give")
    void movedDates() {
        final Leg fixed = fund().build().getTerms().leg();
        final ScheduleTerms schedule = fixed.coupons().getFirst().schedule().toBuilder()
                .setCalendar(Calendars.WEEKENDS_ONLY).setCouponAdjustment(DateAdjustments.FOLLOWING)
                .setInterestFollowsAdjustment(true).build();
        final Leg moved = fixed.toBuilder().setCoupons(List.of(new CouponSegment(START,
                fixed.coupons().getFirst().coupon(), schedule)))
                .setPrincipal(new SinkingFund(List.of(new Repayment(YEAR_3, 25.0, 100.0)))).build();
        final Bond.Builder bond = Bond.builder().setMarket(MARKET).setLeg(moved);
        final LocalDate monday = LocalDate.of(2028, 1, 17);

        refused(() -> bond.copy().addOption(extra(YEAR_3, 100.0)).build(), "options", YEAR_3.toString(),
                monday.toString());
        refused(() -> bond.copy().addOption(new EmbeddedDeliveryOption(List.of(YEAR_3))).build(), "options",
                YEAR_3.toString(), monday.toString());
        assertThat(bond.addOption(extra(monday, 100.0)).addOption(new EmbeddedDeliveryOption(List.of(monday)))
                .build().getOptions()).hasSize(2);
    }

    /// The coupon of Saturday 15 January 2028 moves to Monday, and a day without coupons follows it, to a maturity on
    /// the Sunday. The redemption is scheduled on the Monday too.
    @Test
    @DisplayName("an extra payment on a maturity that the coupon before it moved is refused")
    void movedMaturity() {
        final LocalDate sunday = LocalDate.of(2028, 1, 16);
        final LocalDate monday = LocalDate.of(2028, 1, 17);
        final Leg fixed = fund().build().getTerms().leg();
        final ScheduleTerms schedule = fixed.coupons().getFirst().schedule().toBuilder()
                .setCalendar(Calendars.WEEKENDS_ONLY).setCouponAdjustment(DateAdjustments.FOLLOWING)
                .setInterestFollowsAdjustment(true).setLastRegularDate(YEAR_3).build();
        final Leg leg = fixed.toBuilder().setMaturityDate(sunday).setPrincipal(BulletPrincipal.AT_PAR)
                .setCoupons(List.of(new CouponSegment(START, fixed.coupons().getFirst().coupon(), schedule),
                        new CouponSegment(YEAR_3, new NoCoupon(), fixed.coupons().getFirst().schedule()))).build();
        final Bond.Builder bond = Bond.builder().setMarket(MARKET).setLeg(leg)
                .setYieldBasis(InterestRateBases.DEFAULT);

        refused(() -> bond.copy().addOption(extra(sunday, 100.0)).build(), "options", sunday.toString(),
                monday.toString());
        assertThat(bond.addOption(extra(monday, 100.0)).build().getOptions()).hasSize(1);
    }

    @Test
    @DisplayName("the parts of each option that do not go together are refused by name")
    void parts() {
        refused(() -> new EmbeddedDeliveryOption(List.of(YEAR_4, YEAR_2)), "dates");
        refused(() -> new EmbeddedDeliveryOption(new EuropeanOptionStyle(YEAR_2, 0), false), "exerciseStyle");
        refused(() -> new EmbeddedSinkingOption(List.of(YEAR_2, YEAR_2), List.of(0.1, 0.1), List.of(1.0, 1.0)),
                "dates");
        refused(() -> new EmbeddedSinkingOption(List.of(YEAR_2), List.of(0.1, 0.1), List.of(1.0)), "fractions");
        refused(() -> new EmbeddedSinkingOption(List.of(YEAR_2), List.of(0.1), List.of()), "prices");
        for (final double fraction : new double[] {0.0, -0.1, 1.1, Double.NaN}) {
            refused(() -> new EmbeddedSinkingOption(List.of(YEAR_2), List.of(fraction), List.of(1.0)), "fractions");
        }
        for (final double price : new double[] {-1.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            refused(() -> extra(YEAR_2, price), "prices");
        }
        refused(() -> extra(YEAR_2, 100.0).isExercised(YEAR_3, 100.0, ExerciseStrategy.ALWAYS, 100.0, 100.0,
                Scenario.empty()), "exerciseDate");
    }

    @Test
    @DisplayName("the bond's builder makes both, a value for every date or one for each")
    void builders() {
        final Bond bond = fund()
                .addDeliveryOption().setBermudanOptionStyle().setNoticeDays(20).addExerciseDate(YEAR_2)
                        .addExerciseDate(YEAR_4).done().done()
                .addSinkingOption().setFraction(0.1).setBermudanOptionStyle().setNoticeDays(0)
                        .addExerciseDate(YEAR_2).addExerciseDate(YEAR_3).done().done()
                .addSinkingOption().setFractions(List.of(0.1, 0.2)).setPrices(List.of(100.0, 101.0))
                        .setIsDefeased(true).setBermudanOptionStyle().setNoticeDays(0).addExerciseDate(YEAR_2)
                        .addExerciseDate(YEAR_4).done().done()
                .addSinkingOption().setFraction(0.3).setPrice(100.0).setBermudanOptionStyle().setNoticeDays(0)
                        .addExerciseDate(YEAR_2).done().done()
                .build();

        assertThat(bond.getOptions().get(0).getNoticeDays()).isEqualTo(20);
        assertThat(((EmbeddedSinkingOption) bond.getOptions().get(1)).getPrices()).containsExactly(100.0, 100.0);
        assertThat(((EmbeddedSinkingOption) bond.getOptions().get(1)).getFractions()).containsExactly(0.1, 0.1);
        assertThat(((EmbeddedSinkingOption) bond.getOptions().get(2)).getFractions()).containsExactly(0.1, 0.2);
        assertTrue(bond.getOptions().get(2).isDefeased());
        assertThat(((EmbeddedSinkingOption) bond.getOptions().get(3)).getPrices()).containsExactly(100.0);
        assertThrows(IncompleteBuilderException.class, () -> fund().addDeliveryOption().done());
        assertThrows(IncompleteBuilderException.class, () -> fund().addSinkingOption().setFraction(0.1).done());
        assertThrows(IncompleteBuilderException.class, () -> fund().addSinkingOption().setBermudanOptionStyle()
                .addExerciseDate(YEAR_2).done().done());
    }

    @Test
    @DisplayName("a delivery option is no evaluation of a walk, and its dates are those in force and optimal")
    void deliveryIsNotExercised() {
        final EmbeddedDeliveryOption delivery = new EmbeddedDeliveryOption(
                new BermudanOptionStyle(List.of(YEAR_2, YEAR_4), 30), false);
        final List<EmbeddedOption> options = List.of(delivery);
        final LocalDate late = YEAR_2.minusDays(10);

        assertThat(EmbeddedOption.remainingEvaluations(options, START, OptionConventions.ALL_OPTIMAL)).isEmpty();
        assertThat(EmbeddedOption.remainingEvaluationsForModel(options, START, OptionConventions.ALL_OPTIMAL,
                List.of(YEAR_2))).isEmpty();
        assertThat(EmbeddedOption.deliveryDates(options, START, OptionConventions.ALL_OPTIMAL))
                .containsExactly(YEAR_2, YEAR_4);
        assertThat(EmbeddedOption.deliveryDates(options, late, OptionConventions.ALL_OPTIMAL))
                .containsExactly(YEAR_4);
        assertThat(EmbeddedOption.deliveryDates(options, START, OptionConventions.ONLY_OPTIMAL_CALLS)).isEmpty();
        assertThat(EmbeddedOption.deliveryDates(List.of(new EmbeddedDeliveryOption(delivery.getExerciseStyle(), true)),
                START, OptionConventions.ALL_OPTIMAL)).isEmpty();
        assertFalse(delivery.isExercised(200.0, ExerciseStrategy.ALWAYS, 100.0, 100.0, Scenario.empty()));
        assertThat(delivery.getCashflowOnExercise(YEAR_2, ExerciseStrategy.ALWAYS, 100.0, 100.0, Scenario.empty())
                .getCashAmount(Scenario.empty(), 100.0)).isZero();
    }

    @Test
    @DisplayName("each is the issuer's, in part, and depends on rates under an optimal strategy alone")
    void kind() {
        for (final EmbeddedOption option : List.of(new EmbeddedDeliveryOption(List.of(YEAR_2)),
                extra(YEAR_2, 100.0))) {
            assertTrue(option.isIssuerOption());
            assertFalse(option.isHolderOption());
            assertFalse(option.isFullRedemption());
            assertTrue(option.isExerciseRateDependent(ExerciseStrategy.OPTIMAL));
            assertFalse(option.isExerciseRateDependent(ExerciseStrategy.ALWAYS_PROPORTIONAL));
        }
        final EmbeddedSinkingOption two = new EmbeddedSinkingOption(List.of(YEAR_2, YEAR_4), List.of(0.1, 0.1),
                List.of(100.0, 110.0));
        // Asked without a date, it answers for the first.
        assertTrue(two.isExercised(105.0, ExerciseStrategy.OPTIMAL, 100.0, 100.0, Scenario.empty()));
        assertFalse(two.isExercised(YEAR_4, 105.0, ExerciseStrategy.OPTIMAL, 100.0, 100.0, Scenario.empty()));
        assertFalse(new EmbeddedSinkingOption(two.getExerciseStyle(), two.getFractions(), two.getPrices(), true)
                .isExercised(105.0, ExerciseStrategy.ALWAYS, 100.0, 100.0, Scenario.empty()));
        assertThat(two.getDates()).containsExactly(YEAR_2, YEAR_4);
    }

    @Test
    @DisplayName("options of the same parts are equal, and of others are not")
    void equality() {
        final EmbeddedOption delivery = new EmbeddedDeliveryOption(List.of(YEAR_2));
        final EmbeddedOption extra = extra(YEAR_2, 100.0);

        assertEquals(new EmbeddedDeliveryOption(List.of(YEAR_2)), delivery);
        assertEquals(new EmbeddedDeliveryOption(List.of(YEAR_2)).hashCode(), delivery.hashCode());
        assertNotEquals(new EmbeddedDeliveryOption(List.of(YEAR_4)), delivery);
        assertNotEquals(delivery, extra);
        assertNotEquals(extra, delivery);
        assertEquals(extra(YEAR_2, 100.0), extra);
        assertEquals(extra(YEAR_2, 100.0).hashCode(), extra.hashCode());
        assertNotEquals(extra(YEAR_2, 101.0), extra);
        assertNotEquals(new EmbeddedSinkingOption(List.of(YEAR_2), List.of(0.2), List.of(100.0)), extra);
        assertThat(delivery.toString()).contains(YEAR_2.toString());
        assertThat(extra.toString()).contains("0.1");
    }

    /// After the first quarter is retired, by delivery or in cash, the seller has its payment.
    @Test
    @DisplayName("once a quarter of the issue is retired, a bond with a delivery option is as one without")
    void afterARepayment() {
        final Bond without = fund().build();
        final Bond with = fund().addOption(new EmbeddedDeliveryOption(List.of(YEAR_2, YEAR_4))).build();
        final LocalDate settle = LocalDate.of(2027, 3, 15);
        final List<Analysis> both = List.of(without, with).stream().map(bond -> bond.analyze(
                Quote.ofPrice(74.0, settle, MARKET), Set.of(Measures.PRESENT_VALUE, Measures.ACCRUED, Measures.DV01,
                        Measures.YIELD), Scenario.empty())).toList();

        for (final var measure : List.of(Measures.PRESENT_VALUE, Measures.ACCRUED, Measures.DV01, Measures.YIELD)) {
            assertEquals(both.get(0).getDouble(measure), both.get(1).getDouble(measure));
        }
        assertEquals(75.0, with.getPricingTerms().notional(settle, Scenario.empty()));
        // 60 days of 5% on the 75 left.
        assertThat(both.get(1).getDouble(Measures.ACCRUED)).isCloseTo(75.0 * 0.05 * 60 / 360, within(1e-12));
    }
}
