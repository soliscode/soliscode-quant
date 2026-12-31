/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */
package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.pricing.PerpetualTail;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.calendar.YearNotCoveredException;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/// The cash flows of a perpetual leg, how far they are made, and the legs that cannot be one (F-002 requirements R-21,
/// design section 6).
@DisplayName("A perpetual leg")
class PerpetualLegTest {

    private static final LocalDate START = LocalDate.of(2025, 12, 1);

    private static final LocalDate CHANGE = LocalDate.of(2030, 12, 1);

    private static Leg.Builder leg(final CouponTerms coupon, final ScheduleTerms schedule) {
        return leg(new CouponSegment(START, coupon, schedule));
    }

    private static Leg.Builder leg(final CouponSegment... segments) {
        return TestLegs.leg(START, CHANGE).setMaturity(Maturity.perpetual()).setCoupons(List.of(segments));
    }

    private static CouponTerms fixed() {
        return TestLegs.fixed(0.05).build();
    }

    private static PerpetualTail tail(final Leg leg) {
        return CashflowGenerator.generate(leg).tail().orElseThrow();
    }

    private static void refused(final Leg.Builder leg, final String name) {
        assertThatIllegalArgumentException().isThrownBy(leg::build).withMessageStartingWith(name);
    }

    @ParameterizedTest(name = "every {0} months: from {1} to {2}")
    @CsvSource({"1, 2186-01-01, 2190-01-01", "6, 2186-06-01, 2190-06-01", "12, 2186-12-01, 2190-12-01",
        "9, 2178-03-01, 2190-03-01", "11, 2146-01-01, 2190-01-01"})
    @DisplayName("repeats a cycle of whole periods and whole leap cycles, to the first coupon from 1 January 2190")
    void cycles(final int months, final LocalDate start, final LocalDate last) {
        final PerpetualTail tail = tail(leg(fixed(), TestLegs.months(months).setCalendar(Calendars.NONE).build())
                .build());

        assertThat(tail.last()).isBetween(LocalDate.of(2190, 1, 1), LocalDate.of(2190, 12, 1));
        assertThat(tail.last()).isEqualTo(last);
        assertThat(tail.cycleStart()).isEqualTo(start);
    }

    @Test
    @DisplayName("is made for fifty years after its last change, and one cycle more where 2200 has no leap day")
    void lateChanges() {
        // 50 years from June 2145 is June 2195; from June 2151, June 2201, whose four years from 2197 span 2200.
        assertThat(tail(leg(steps(LocalDate.of(2145, 6, 1)), TestLegs.months(6).build()).build()))
                .isEqualTo(new PerpetualTail(LocalDate.of(2191, 6, 1), LocalDate.of(2195, 6, 1)));
        assertThat(tail(leg(steps(LocalDate.of(2151, 6, 1)), TestLegs.months(6).build()).build()))
                .isEqualTo(new PerpetualTail(LocalDate.of(2201, 6, 1), LocalDate.of(2205, 6, 1)));
        // From the end of February 2196, a leap year's, to 28 February 2200 is a day short of four years.
        final LocalDate monthEnd = LocalDate.of(2026, 2, 28);
        final Leg monthEnds = TestLegs.leg(monthEnd, CHANGE).setMaturity(Maturity.perpetual())
                .addCoupons(new CouponSegment(monthEnd, fixed(),
                        TestLegs.months(6).setRoll(RollConventions.END_OF_MONTH).build())).build();
        assertThat(CashflowGenerator.generate(monthEnds, callOn(LocalDate.of(2149, 12, 1))).tail())
                .contains(new PerpetualTail(LocalDate.of(2200, 2, 28), LocalDate.of(2204, 2, 29)));
        assertThatIllegalArgumentException().isThrownBy(() -> CashflowGenerator.generate(leg(fixed(),
                        TestLegs.months(6).build()).build(), callOn(LocalDate.MAX)))
                .withMessageStartingWith("options").withMessageContaining("9999");
    }

    private static List<EmbeddedOption> callOn(final LocalDate date) {
        return List.of(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(date, 0), false));
    }

    private static CouponTerms steps(final LocalDate step) {
        return FixedCouponTerms.builder().setRates(List.of(new RateStep(START, 0.05), new RateStep(step, 0.06)))
                .setBasis(TestLegs.THIRTY_360).build();
    }

    @Test
    @DisplayName("counts its dates forward, from its first regular date or its start")
    void forward() {
        final LocalDate first = LocalDate.of(2026, 3, 15);
        final LegCashflows cashflows = CashflowGenerator.generate(leg(fixed(), TestLegs.months(6)
                .setFirstRegularDate(first).setCalendar(Calendars.NONE).build()).build());

        assertThat(TestLegs.paidOn(cashflows).subList(0, 3)).containsExactly(first, LocalDate.of(2026, 9, 15),
                LocalDate.of(2027, 3, 15));
        // 104 days on 30/360 from 1 December to 15 March.
        assertThat(TestLegs.amounts(cashflows)[0]).isCloseTo(5.0 * 104.0 / 360.0, within(1e-12));
        refused(leg(fixed(), TestLegs.months(6).setRoll(RollConventions.dayOfMonth(15)).build()), "schedule");
    }

    @Test
    @DisplayName("is made on a calendar that ends in 2052, by its holidays until then and weekends after")
    void beyondItsCalendar() {
        final ExCouponRule rule = ExCouponRule.builder().setCount(5, ExCouponRule.DayKind.BUSINESS_DAYS)
                .setAnchor(ExCouponRule.Anchor.PAYMENT_DATE).setCalendar(Calendars.WELLINGTON)
                .setFirstWithout(ExCouponRule.FirstWithout.ON_DATE).build();
        final ScheduleTerms schedule = TestLegs.months(1).setCalendar(Calendars.WELLINGTON).setExCoupon(rule).build();
        final Leg leg = leg(fixed(), schedule).build();
        final List<LocalDate> paid = TestLegs.paidOn(CashflowGenerator.generate(leg));

        // 1 January 2027 is a Friday, and 4 January Wellington's holiday for the day after New Year's Day.
        assertThat(paid).contains(LocalDate.of(2027, 1, 5)).doesNotContain(LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 4));
        // 1 January 2100, a Friday.
        assertThat(paid).contains(LocalDate.of(2100, 1, 1));
        assertThatThrownBy(() -> leg.toBuilder().setMaturityDate(LocalDate.of(2100, 1, 1)).build())
                .isInstanceOf(YearNotCoveredException.class);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Refusals
    // ----------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("is refused on a last schedule in days or with a last regular date, and not on an earlier one in days")
    void schedules() {
        final ScheduleTerms days = TestLegs.months(6).setPeriod(Period.ofDays(182)).build();

        refused(leg(fixed(), days), "schedule");
        refused(leg(fixed(), TestLegs.months(6).setLastRegularDate(CHANGE).build()), "lastRegularDate");
        final LocalDate change = START.plusDays(364);
        assertThat(CashflowGenerator.generate(leg(new CouponSegment(START, fixed(), days), new CouponSegment(change,
                fixed(), TestLegs.months(6).setCalendar(Calendars.NONE).build())).build()).couponPeriods().get(1)
                .scheduled().getEndDate()).isEqualTo(change);
    }

    @Test
    @DisplayName("is refused where its last segment does not pay each period, or does not say from when it repeats")
    void coupons() {
        final ScheduleTerms schedule = TestLegs.months(6).build();

        refused(leg(new NoCoupon(), schedule), "coupons");
        refused(leg(new InterestAtMaturityTerms(0.05, TestLegs.THIRTY_360), schedule), "coupons");
        refused(leg(new Silent(), schedule), "coupon:");
        // Before the last, a coupon need not say, or be paid.
        for (final CouponTerms before : List.of(new Silent(), new NoCoupon())) {
            assertThat(tail(leg(new CouponSegment(START, before, schedule), new CouponSegment(CHANGE, fixed(),
                    schedule)).build()).last()).isEqualTo(LocalDate.of(2190, 6, 1));
        }
    }

    /// A fixed coupon that does not say from when it repeats.
    private record Silent() implements CouponTerms {

        @Override
        public InterestPayment coupon(final CouponPeriod period) {
            return fixed().coupon(period);
        }
    }

    @Test
    @DisplayName("is refused with principal that is repaid before a maturity, and pays none that is not repaid")
    void principal() {
        final Leg.Builder leg = leg(fixed(), TestLegs.months(6).build());

        refused(leg.copy().setPrincipal(new ScheduledPrincipal(List.of(new Repayment(CHANGE, 100.0, 100.0)))),
                "principal");
        refused(leg.copy().setPrincipal(new Notional(true)), "principal");
        assertThat(CashflowGenerator.generate(leg.copy().setPrincipal(new Notional(false)).build()).schedule().stream()
                .noneMatch(Cashflow::isPrincipal)).isTrue();
    }

    /// A notional of a caller's own.
    private record Notional(boolean repaysNotional) implements PrincipalTerms {

        @Override
        public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
            return List.of();
        }
    }

    @Test
    @DisplayName("is refused with an indexation, whose payments grow without end")
    void indexation() {
        refused(leg(fixed(), TestLegs.months(6).build()).setIndexation(IndexationTerms.builder()
                .setIndex(Symbol.of("CPI", IndexPath.class)).setReference((index, date, rounding) -> 1.0)
                .setBase(new IndexBase.ReferenceDate(START)).setRounding(IndexRounding.NONE)
                .setFloor(DeflationFloor.PRINCIPAL).setUplift(UpliftPayment.AT_REDEMPTION).build()), "indexation");
    }

    @Test
    @DisplayName("counts a replaced ex-coupon date as a change")
    void replacedExCoupon() {
        final LocalDate coupon = LocalDate.of(2145, 6, 1);
        final ExCouponRule rule = ExCouponRule.builder().setCount(5, ExCouponRule.DayKind.CALENDAR_DAYS)
                .setAnchor(ExCouponRule.Anchor.SCHEDULED_DATE).setCalendar(Calendars.NONE)
                .setFirstWithout(ExCouponRule.FirstWithout.ON_DATE)
                .setReplacements(Map.of(coupon, coupon.minusDays(9))).build();

        assertThat(tail(leg(fixed(), TestLegs.months(6).setExCoupon(rule).build()).build()).last())
                .isEqualTo(LocalDate.of(2195, 6, 1));
    }

    @Test
    @DisplayName("a coupon says from when it repeats: a fixed one from its last step, a floating one always")
    void repeatsFrom() {
        assertThat(steps(CHANGE).repeatsFrom()).contains(CHANGE);
        assertThat(new FloatingCouponTerms(IndexedRate.of(Floaters.INDEX, 0.0), Floaters.ACT_360, Floaters.COMPOUNDED)
                .repeatsFrom()).contains(LocalDate.MIN);
        assertThat(new Silent().repeatsFrom()).isEqualTo(Optional.empty());
        assertThat(BulletPrincipal.AT_PAR.repaysOnlyAtMaturity()).isTrue();
        assertThat(new Notional(true).repaysOnlyAtMaturity()).isFalse();
    }
}
