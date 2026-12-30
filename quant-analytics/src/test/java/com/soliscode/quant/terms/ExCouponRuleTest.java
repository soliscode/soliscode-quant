/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The ex-coupon date of a coupon and the accrued interest around it (F-002 requirements R-15 and R-16). The gilt's
/// dates are the UK Debt Management Office's (*About Gilts*): "for a payment due on 31 January 2025 the ex-dividend
/// date is 22 January 2025", which still carries the dividend (*Formulae for Calculating Gilt Prices from Yields*, 4th
/// edition, section 3). The others are counted on the calendar by hand.
@DisplayName("Ex-coupon rules")
class ExCouponRuleTest {

    private static final double TOLERANCE = 1e-12;

    /// A Saturday, paid on Monday the 17th.
    private static final LocalDate SCHEDULED = LocalDate.of(2025, 11, 15);
    private static final LocalDate PAID = LocalDate.of(2025, 11, 17);

    private static final LocalDate JULY_2024 = LocalDate.of(2024, 7, 31);
    private static final LocalDate JANUARY_2025 = LocalDate.of(2025, 1, 31);
    private static final LocalDate JANUARY_2026 = LocalDate.of(2026, 1, 31);

    private static ExCouponRule.Builder days(final int count, final ExCouponRule.DayKind kind) {
        return ExCouponRule.builder().setCount(count, kind).setAnchor(ExCouponRule.Anchor.SCHEDULED_DATE)
                .setCalendar(Calendars.WEEKENDS_ONLY).setFirstWithout(ExCouponRule.FirstWithout.ON_DATE);
    }

    /// Seven business days before the dividend, whose own date still carries it.
    private static ExCouponRule.Builder gilt() {
        return days(7, ExCouponRule.DayKind.BUSINESS_DAYS).setCalendar(Calendars.LONDON)
                .setFirstWithout(ExCouponRule.FirstWithout.NEXT_BUSINESS_DAY);
    }

    private static LocalDate firstWithout(final ExCouponRule.Builder rule) {
        return rule.build().exCoupon(SCHEDULED, PAID).firstWithout();
    }

    /// 4% on 31 January and 31 July to 31 January 2026.
    private static LegCashflows gilt(final ExCouponRule rule) {
        return CashflowGenerator.generate(TestLegs.leg(JULY_2024, JANUARY_2026,
                TestLegs.fixed(0.04).setBasis(TestLegs.basis(DayCounts.ACTUAL_ACTUAL_ICMA)).build(),
                TestLegs.months(6).setRoll(RollConventions.END_OF_MONTH).setCalendar(Calendars.LONDON)
                        .setExCoupon(rule).build()));
    }

    @Test
    @DisplayName("a gilt settles without the dividend of 31 January 2025 from 23 January")
    void giltDate() {
        assertEquals(LocalDate.of(2025, 1, 23),
                gilt().build().exCoupon(JANUARY_2025, JANUARY_2025).firstWithout());
    }

    @Test
    @DisplayName("calendar days are counted from the scheduled date or from the payment date")
    void calendarDays() {
        assertEquals(LocalDate.of(2025, 11, 5), firstWithout(days(10, ExCouponRule.DayKind.CALENDAR_DAYS)));
        assertEquals(LocalDate.of(2025, 11, 7), firstWithout(days(10, ExCouponRule.DayKind.CALENDAR_DAYS)
                .setAnchor(ExCouponRule.Anchor.PAYMENT_DATE)));
    }

    /// 14 days before 15 November is Saturday 1 November.
    @Test
    @DisplayName("the date counted may roll back, and the first settlement without the coupon be the day after it")
    void rollBackAndNextDay() {
        final ExCouponRule.Builder rule = days(14, ExCouponRule.DayKind.CALENDAR_DAYS);
        assertEquals(LocalDate.of(2025, 11, 1), firstWithout(rule));

        rule.setRollBack(true);
        assertEquals(LocalDate.of(2025, 10, 31), firstWithout(rule));
        assertEquals(LocalDate.of(2025, 11, 1),
                firstWithout(rule.setFirstWithout(ExCouponRule.FirstWithout.NEXT_DAY)));
        assertEquals(LocalDate.of(2025, 11, 3),
                firstWithout(rule.setFirstWithout(ExCouponRule.FirstWithout.NEXT_BUSINESS_DAY)));
    }

    @Test
    @DisplayName("a replacement gives the date of one coupon")
    void replacement() {
        final LocalDate replaced = LocalDate.of(2025, 11, 10);
        final ExCouponRule rule = days(10, ExCouponRule.DayKind.CALENDAR_DAYS)
                .setReplacements(Map.of(SCHEDULED, replaced)).build();

        assertEquals(replaced, rule.exCoupon(SCHEDULED, PAID).firstWithout());
        assertEquals(LocalDate.of(2025, 8, 5),
                rule.exCoupon(LocalDate.of(2025, 8, 15), LocalDate.of(2025, 8, 15)).firstWithout());
    }

    /// The half year to 31 January 2025 has 184 days, 175 of them by 22 January. From the 23rd the buyer is owed the
    /// eight days that are left.
    @Test
    @DisplayName("from the ex-coupon date the accrued interest is negative")
    void negativeAccrual() {
        final LegCashflows cashflows = gilt(gilt().build());

        assertEquals(2.0 * 175 / 184, cashflows.accruedInterest(LocalDate.of(2025, 1, 22), Scenario.empty()),
                TOLERANCE);
        assertEquals(-2.0 * 8 / 184, cashflows.accruedInterest(LocalDate.of(2025, 1, 23), Scenario.empty()),
                TOLERANCE);
    }

    /// The next half year, to 31 July 2025, has 181 days.
    @Test
    @DisplayName("terms that say zero accrue nothing from the ex-coupon date to the end of the period")
    void zeroAccrual() {
        final LegCashflows cashflows = gilt(gilt().setAccrual(ExAccrual.ZERO).build());

        assertEquals(2.0 * 175 / 184, cashflows.accruedInterest(LocalDate.of(2025, 1, 22), Scenario.empty()),
                TOLERANCE);
        for (LocalDate settle = LocalDate.of(2025, 1, 23); settle.isBefore(JANUARY_2025);
                settle = settle.plusDays(1)) {
            assertEquals(0.0, cashflows.accruedInterest(settle, Scenario.empty()), "settled on " + settle);
        }
        assertEquals(2.0 / 181, cashflows.accruedInterest(LocalDate.of(2025, 2, 1), Scenario.empty()), TOLERANCE);
    }
}
