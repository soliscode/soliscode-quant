/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.function.UnaryOperator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.SwapMarket;
import com.soliscode.quant.market.catalog.SwapMarkets;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.FixedCouponTerms;
import com.soliscode.quant.terms.Floaters;
import com.soliscode.quant.terms.FloatingCouponTerms;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.NotionalOnly;
import com.soliscode.quant.terms.OvernightObservation;
import com.soliscode.quant.terms.ScheduleTerms;
import com.soliscode.quant.terms.Side;
import com.soliscode.quant.terms.SwapTerms;
import com.soliscode.quant.terms.catalog.SwapType;
import com.soliscode.quant.terms.catalog.SwapTypes;
import com.soliscode.quant.terms.catalog.TermsSetting;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// How a swap is made (F-002 requirements R-42 and R-44, design section 9).
@DisplayName("Swap.Builder")
class SwapBuilderTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2028, 1, 15);

    private static Swap.Builder dated(final SwapType type) {
        return Swap.builder(type).setStartDate(START).setMaturityDate(MATURITY).setFixedSide(Side.PAY)
                .setFixedRate(0.04);
    }

    private static ScheduleTerms schedule(final Swap swap, final int leg) {
        return swap.getTerms().legs().get(leg).coupons().getFirst().schedule();
    }

    private static FixedCouponTerms fixed(final Swap swap) {
        return (FixedCouponTerms) swap.getTerms().legs().getFirst().coupons().getFirst().coupon();
    }

    private static FloatingCouponTerms floating(final Swap swap) {
        return (FloatingCouponTerms) swap.getTerms().legs().getLast().coupons().getFirst().coupon();
    }

    @Test
    @DisplayName("A type makes the fixed leg and then the floating one, on a notional that is never paid")
    void typedLegs() {
        final Swap swap = dated(SwapTypes.GBP_SONIA_OIS).setFloatingSpread(0.002).setNotional(5_000.0).build();
        final List<Leg> legs = swap.getTerms().legs();

        assertThat(legs).extracting(Leg::side).containsExactly(Side.PAY, Side.RECEIVE);
        assertThat(legs).extracting(Leg::notional).containsExactly(5_000.0, 5_000.0);
        assertThat(legs).extracting(Leg::principal).containsOnly(new NotionalOnly());
        assertThat(fixed(swap).rates().getFirst().rate()).isEqualTo(0.04);
        assertThat(floating(swap).rate().spread()).isEqualTo(0.002);
        assertThat(swap.getTerms().market()).isEqualTo(SwapMarkets.GBP);
        assertThat(dated(SwapTypes.GBP_SONIA_OIS).build().getTerms().legs().getFirst().notional()).isEqualTo(100.0);
        assertThat(dated(SwapTypes.GBP_SONIA_OIS).setFixedSide(Side.RECEIVE).build().getTerms().legs())
                .extracting(Leg::side).containsExactly(Side.RECEIVE, Side.PAY);
    }

    @Test
    @DisplayName("Each convention of the type can be replaced")
    void replaced() {
        final OvernightObservation observation = OvernightObservation.compounded(Calendars.NONE);
        final Swap swap = dated(SwapTypes.GBP_SONIA_OIS).setFixedDayCount(DayCounts.THIRTY_360_ISDA)
                .setFloatingDayCount(DayCounts.ACTUAL_360).setFixedPeriod(Period.ofMonths(6))
                .setFloatingPeriod(Period.ofMonths(3)).setDateAdjustment(DateAdjustments.FOLLOWING)
                .setRollConvention(RollConventions.END_OF_MONTH).setPaymentLag(3).setInterestFollowsAdjustment(false)
                .setIndex(Floaters.INDEX).setObservation(observation)
                .setHolidayCalendar(Calendars.WEEKENDS_ONLY).build();

        assertThat(fixed(swap).basis().getDayCount()).isEqualTo(DayCounts.THIRTY_360_ISDA);
        assertThat(floating(swap).basis().getDayCount()).isEqualTo(DayCounts.ACTUAL_360);
        assertThat(floating(swap).rate().index()).isEqualTo(Floaters.INDEX);
        assertThat(floating(swap).observation()).isEqualTo(observation);
        assertThat(schedule(swap, 0).period()).isEqualTo(Period.ofMonths(6));
        assertThat(schedule(swap, 1).period()).isEqualTo(Period.ofMonths(3));
        for (int leg = 0; leg < 2; leg++) {
            assertThat(schedule(swap, leg).couponAdjustment()).isEqualTo(DateAdjustments.FOLLOWING);
            assertThat(schedule(swap, leg).redemptionAdjustment()).isEqualTo(DateAdjustments.FOLLOWING);
            assertThat(schedule(swap, leg).roll()).isEqualTo(RollConventions.END_OF_MONTH);
            assertThat(schedule(swap, leg).paymentLag()).isEqualTo(3);
            assertThat(schedule(swap, leg).interestFollowsAdjustment()).isFalse();
            assertThat(schedule(swap, leg).calendar()).isEqualTo(Calendars.WEEKENDS_ONLY);
        }
        assertThat(swap.getTerms().settlementCalendar()).isEqualTo(Calendars.WEEKENDS_ONLY);
        assertThat(swap.toBuilder().build().getTerms()).isEqualTo(swap.getTerms());
    }

    @Test
    @DisplayName("What is needed and not given is named")
    void incomplete() {
        final Swap.Builder type = Swap.builder(SwapTypes.GBP_SONIA_OIS);
        assertIncomplete(type, "fixedSide");
        assertIncomplete(type.setFixedSide(Side.PAY), "fixedRate");
        assertIncomplete(type.setFixedRate(0.04), "startDate");
        assertIncomplete(type.setStartDate(START), "maturityDate");
        assertThat(type.setMaturityDate(MATURITY).build()).isNotNull();

        assertIncomplete(Swap.builder(), "market");
        assertIncomplete(Swap.builder().setMarket(Swaps.MARKET), "legs");
    }

    private static void assertIncomplete(final Swap.Builder builder, final String name) {
        assertThatExceptionOfType(IncompleteBuilderException.class).isThrownBy(builder::build)
                .withMessageContaining(name);
    }

    @Test
    @DisplayName("SOFR and €STR swaps are refused until the caller sets what has no source")
    void unsourced() {
        assertThatIllegalArgumentException().isThrownBy(() -> dated(SwapTypes.USD_SOFR_OIS).build())
                .withMessageContaining("USD.SOFR.OIS").withMessageContaining("[DATE_ADJUSTMENT, PAYMENT_CALENDAR]");
        assertThatIllegalArgumentException().isThrownBy(() -> dated(SwapTypes.USD_SOFR_OIS)
                .setHolidayCalendar(Calendars.US_FEDERAL_RESERVE).build())
                .withMessageContaining("[DATE_ADJUSTMENT]");
        assertThat(dated(SwapTypes.USD_SOFR_OIS).setHolidayCalendar(Calendars.US_FEDERAL_RESERVE)
                .setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING).build()).isNotNull();

        assertThatIllegalArgumentException().isThrownBy(() -> dated(SwapTypes.EUR_ESTR_OIS)
                .setHolidayCalendar(Calendars.TARGET).setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING).build())
                .withMessageContaining("[SETTLEMENT_LAG]");
        assertThat(dated(SwapTypes.EUR_ESTR_OIS).setMarket(SwapMarkets.EUR)
                .setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING).build()).isNotNull();
    }

    private static SwapType asking(final TermsSetting setting) {
        return SwapTypes.GBP_SONIA_OIS.toBuilder().addUnsourced(setting).build();
    }

    private static void assertAnswered(final TermsSetting setting, final UnaryOperator<Swap.Builder> answer) {
        assertThatIllegalArgumentException().isThrownBy(() -> dated(asking(setting)).build())
                .withMessageContaining("[" + setting + "]");
        assertThat(answer.apply(dated(asking(setting))).build()).isNotNull();
    }

    @Test
    @DisplayName("Each convention is answered by its own setting, and one of two legs' by both")
    void answers() {
        assertAnswered(TermsSetting.ROLL_CONVENTION, b -> b.setRollConvention(RollConventions.NONE));
        assertAnswered(TermsSetting.PAYMENT_LAG, b -> b.setPaymentLag(0));
        assertAnswered(TermsSetting.ACCRUAL_DATES, b -> b.setInterestFollowsAdjustment(true));
        assertAnswered(TermsSetting.INDEX_OBSERVATION,
                b -> b.setObservation(OvernightObservation.compounded(Calendars.LONDON)));
        assertAnswered(TermsSetting.PAYMENT_CALENDAR, b -> b.setMarket(SwapMarkets.GBP));
        assertAnswered(TermsSetting.COUPON_DAY_COUNT, b -> b.setFixedDayCount(DayCounts.ACTUAL_360)
                .setFloatingDayCount(DayCounts.ACTUAL_360));
        assertAnswered(TermsSetting.COUPON_FREQUENCY, b -> b.setFixedPeriod(Period.ofYears(1))
                .setFloatingPeriod(Period.ofYears(1)));
        assertThatIllegalArgumentException().isThrownBy(() -> dated(asking(TermsSetting.COUPON_DAY_COUNT))
                .setFixedDayCount(DayCounts.ACTUAL_360).build()).withMessageContaining("[COUPON_DAY_COUNT]");
    }

    @Test
    @DisplayName("Legs given whole take no setting beside them, and answer for a type but for its settlement")
    void wholeLegs() {
        final Leg pay = Swaps.oneYear(Side.PAY, Swaps.fixed(0.04));
        final Leg receive = Swaps.oneYear(Side.RECEIVE, Swaps.floating(Floaters.INDEX, 0.0));
        final Swap swap = Swap.builder().setMarket(Swaps.MARKET).setLegs(pay, receive).build();

        assertThat(swap.getTerms()).isEqualTo(SwapTerms.of(Swaps.MARKET, pay, receive));
        assertThat(swap.toBuilder().build().getTerms()).isEqualTo(swap.getTerms());
        assertThat(Swaps.swap(pay, receive).toBuilder().build().getTerms()).isEqualTo(swap.getTerms());
        assertThatIllegalArgumentException().isThrownBy(() -> swap.toBuilder().setFixedRate(0.05).setPaymentLag(1)
                .build()).withMessageStartingWith("legs").withMessageContaining("[fixedRate, paymentLag]");
        assertThatIllegalArgumentException().isThrownBy(() -> Swap.builder().setMarket(Swaps.MARKET)
                .setNotional(5.0).build()).withMessageContaining("[notional]");
        assertThat(Swap.builder(SwapTypes.USD_SOFR_OIS).setLegs(pay, receive).build().getTerms().legs())
                .containsExactly(pay, receive);
        assertThatIllegalArgumentException().isThrownBy(() -> Swap.builder(asking(TermsSetting.SETTLEMENT_LAG))
                .setLegs(List.of(pay, receive)).build()).withMessageContaining("[SETTLEMENT_LAG]");
    }

    @Test
    @DisplayName("A market replaces the calendar, and a calendar set after it is kept")
    void marketAndCalendar() {
        final SwapMarket market = SwapMarkets.GBP.withCalendar(Calendars.NONE);

        assertThat(schedule(dated(SwapTypes.GBP_SONIA_OIS).setHolidayCalendar(Calendars.TARGET).setMarket(market)
                .build(), 0).calendar()).isEqualTo(Calendars.NONE);
        assertThat(schedule(dated(SwapTypes.GBP_SONIA_OIS).setMarket(market).setHolidayCalendar(Calendars.TARGET)
                .build(), 0).calendar()).isEqualTo(Calendars.TARGET);
    }

    @Test
    @DisplayName("A copy of a builder does not change with it")
    void copy() {
        final Swap.Builder builder = dated(SwapTypes.GBP_SONIA_OIS);
        final Swap.Builder copy = builder.copy();
        builder.setFixedRate(0.05);

        assertThat(fixed(copy.build()).rates().getFirst().rate()).isEqualTo(0.04);
        assertThat(builder.self()).isSameAs(builder);
    }

    @Test
    @DisplayName("Nulls are refused, by name")
    void nulls() {
        final Swap.Builder builder = Swap.builder();

        assertThatNullPointerException().isThrownBy(() -> Swap.of(null)).withMessage("terms");
        assertThatNullPointerException().isThrownBy(() -> Swap.builder(null)).withMessage("type");
        assertThatNullPointerException().isThrownBy(() -> builder.setMarket(null)).withMessage("market");
        assertThatNullPointerException().isThrownBy(() -> builder.setHolidayCalendar(null))
                .withMessage("holidayCalendar");
        assertThatNullPointerException().isThrownBy(() -> builder.setStartDate(null)).withMessage("startDate");
        assertThatNullPointerException().isThrownBy(() -> builder.setFixedSide(null)).withMessage("fixedSide");
    }

    @Test
    @DisplayName("An overnight swap of under a year pays once, at its end")
    void underAYear() {
        final Swap swap = dated(SwapTypes.GBP_SONIA_OIS).setMaturityDate(LocalDate.of(2026, 10, 15)).build();

        assertThat(swap.getPricingTerms().getCashflows().stream().map(flow -> flow.getDate()))
                .containsOnly(LocalDate.of(2026, 10, 15)).hasSize(2);
    }
}
