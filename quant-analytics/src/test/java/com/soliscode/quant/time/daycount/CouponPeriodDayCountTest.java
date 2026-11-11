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
package com.soliscode.quant.time.daycount;

import java.time.LocalDate;
import java.time.Period;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.schedule.PeriodicSchedule;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// The coupon-period day count (F-006 design section 3.1): positions k + A/E counted by hand for regular, short-first,
/// long-first and odd-last periods (SSCM's odd-period rules as `sources.md` gives them; MSRB Rule G-33(b)(i)(B)'s
/// N &minus; 1 + (E &minus; A)/E), E fixed at 360/M (FINRA Rule 11620(b)) and counted, and a caller's inner day count.
///
/// Each expected figure is a ratio of days counted by hand (shown in the comments, checked with Python's `datetime`),
/// so the tolerance is 1e-14, a few units of rounding in a quotient of doubles.
@DisplayName("Tests for CouponPeriodDayCount")
class CouponPeriodDayCountTest {

    private static final double TOLERANCE = 1e-14;
    private static final Period SIX_MONTHS = Period.ofMonths(6);

    private static PeriodicSchedule.Builder schedule(final LocalDate start, final LocalDate end) {
        return PeriodicSchedule.builder().setEffectiveDate(start).setTerminationDate(end).setPeriod(SIX_MONTHS);
    }

    private static CouponPeriodDayCount actualDays(final PeriodicSchedule schedule) {
        return schedule.couponPeriodDayCount(DayCounts.ACTUAL_ACTUAL_ICMA, CouponPeriodDayCount.PeriodLength.COUNTED);
    }

    @Test
    @DisplayName("In a regular period the time to the next coupon is (E - A)/E periods, then whole periods")
    void regularPeriod() {
        final CouponPeriodDayCount dayCount = actualDays(schedule(date(2020, 5, 15), date(2025, 5, 15)).build());
        final LocalDate settle = date(2023, 8, 10);

        // A = 15 May 2023 to 10 Aug 2023 = 16 + 30 + 31 + 10 = 87; E = 15 May to 15 Nov 2023 = 184
        assertThat(dayCount.yearFraction(settle, date(2023, 11, 15))).isCloseTo((184 - 87) / 184.0 / 2,
            within(TOLERANCE));
        // three more whole periods to maturity: (3 + 97/184)/2 = 649/368
        assertThat(dayCount.yearFraction(settle, date(2025, 5, 15))).isCloseTo(649.0 / 368, within(TOLERANCE));
        assertThat(dayCount.yearFraction(date(2025, 5, 15), settle)).isCloseTo(-649.0 / 368, within(TOLERANCE));
        // a coupon date is a whole number of periods from another
        assertThat(dayCount.yearFraction(date(2020, 5, 15), date(2025, 5, 15))).isCloseTo(5.0, within(TOLERANCE));
        assertThat(dayCount.daysBetween(settle, date(2023, 11, 15))).isEqualTo(97);
    }

    @Test
    @DisplayName("A short first period is the days from the dated date over its quasi-coupon period's days")
    void shortFirstPeriod() {
        final CouponPeriodDayCount dayCount = actualDays(schedule(date(2023, 3, 1), date(2025, 5, 15))
            .setFirstRegularDate(date(2023, 5, 15)).build());

        // the quasi-coupon period 15 Nov 2022 to 15 May 2023 is 181 days; 1 March to 15 May is 75 (Appendix B II's
        // r and s for a short first period); the grid is anchored on the last regular date, 15 May 2025, five
        // periods later
        assertThat(dayCount.getAnchor()).isEqualTo(date(2025, 5, 15));
        assertThat(dayCount.couponDate(-5)).isEqualTo(date(2022, 11, 15));
        assertThat(dayCount.yearFraction(date(2023, 3, 1), date(2023, 5, 15))).isCloseTo(75.0 / 181 / 2,
            within(TOLERANCE));
    }

    @Test
    @DisplayName("A long first period counts each part by its own quasi-coupon period")
    void longFirstPeriod() {
        final CouponPeriodDayCount dayCount = actualDays(schedule(date(2022, 10, 1), date(2025, 5, 15))
            .setFirstRegularDate(date(2023, 5, 15)).build());

        // 1 Oct 2022 to 15 Nov 2022 = 45 days of the quasi-coupon period 15 May to 15 Nov 2022 (184 days), then the
        // whole quasi-coupon period 15 Nov 2022 to 15 May 2023: (45/184 + 1)/2 = 229/368
        assertThat(dayCount.yearFraction(date(2022, 10, 1), date(2023, 5, 15))).isCloseTo(229.0 / 368,
            within(TOLERANCE));
        // settlement inside the long period, in its second quasi-coupon period: 15 Nov 2022 to 1 Jan 2023 = 47 days
        // of 181, so (181 - 47)/181 periods to the coupon
        assertThat(dayCount.yearFraction(date(2023, 1, 1), date(2023, 5, 15))).isCloseTo((181 - 47) / 181.0 / 2,
            within(TOLERANCE));
    }

    @Test
    @DisplayName("An odd last period is a fraction of the quasi-coupon period after the last regular date")
    void oddLastPeriod() {
        final CouponPeriodDayCount dayCount = actualDays(schedule(date(2022, 11, 15), date(2025, 2, 1))
            .setLastRegularDate(date(2024, 11, 15)).build());

        // the quasi-coupon period 15 Nov 2024 to 15 May 2025 is 181 days; 15 Nov 2024 to 1 Feb 2025 is 78
        assertThat(dayCount.getAnchor()).isEqualTo(date(2024, 11, 15));
        assertThat(dayCount.couponDate(1)).isEqualTo(date(2025, 5, 15));
        assertThat(dayCount.yearFraction(date(2024, 11, 15), date(2025, 2, 1))).isCloseTo(78.0 / 181 / 2,
            within(TOLERANCE));
        // settlement on 20 Dec 2024, 35 days in: (78 - 35)/181 periods to redemption, 43/362 years
        assertThat(dayCount.yearFraction(date(2024, 12, 20), date(2025, 2, 1))).isCloseTo(43.0 / 362,
            within(TOLERANCE));
        // from a regular coupon date before it: one whole period, then the fraction
        assertThat(dayCount.yearFraction(date(2024, 5, 15), date(2025, 2, 1))).isCloseTo((1 + 78.0 / 181) / 2,
            within(TOLERANCE));
    }

    @Test
    @DisplayName("Under 30/360 a fixed E is 360/M days, a counted E the period's 30/360 days")
    void thirty360FixedAndCountedLength() {
        // an end-of-month bond paying on 31 August and the end of February
        final PeriodicSchedule eom = schedule(date(2023, 8, 31), date(2026, 2, 28)).build();
        final LocalDate settle = date(2024, 4, 10);
        final LocalDate coupon = date(2024, 8, 31);

        // 30/360 ISDA, 29 Feb 2024 to 10 Apr 2024: D1 = 29, D2 = 10, 30 x 2 + (10 - 29) = 41 days
        final CouponPeriodDayCount fixed = eom.couponPeriodDayCount(DayCounts.THIRTY_360_ISDA,
            CouponPeriodDayCount.PeriodLength.NOMINAL);
        assertThat(fixed.position(coupon) - fixed.position(settle)).isCloseTo(1 - 41.0 / 180, within(TOLERANCE));
        assertThat(fixed.yearFraction(settle, coupon)).isCloseTo(139.0 / 360, within(TOLERANCE));

        // counted: 29 Feb to 31 Aug 2024 by 30/360 ISDA is D1 = 29, D2 = 31 (kept, as D1 < 30): 180 + 2 = 182 days
        final CouponPeriodDayCount counted = eom.couponPeriodDayCount(DayCounts.THIRTY_360_ISDA,
            CouponPeriodDayCount.PeriodLength.COUNTED);
        assertThat(counted.yearFraction(settle, coupon)).isCloseTo((1 - 41.0 / 182) / 2, within(TOLERANCE));

        // 30/360 PSA, the month-end inner day count: 29 Feb, the last day of February, is day 30, so 40 days to 10 Apr
        final CouponPeriodDayCount psa = eom.couponPeriodDayCount(DayCounts.THIRTY_360_PSA,
            CouponPeriodDayCount.PeriodLength.NOMINAL);
        assertThat(psa.yearFraction(settle, coupon)).isCloseTo((1 - 40.0 / 180) / 2, within(TOLERANCE));

        // the grid, anchored on the last regular date, 28 Feb 2026, stays on month ends either side of the schedule
        assertThat(fixed.getAnchor()).isEqualTo(date(2026, 2, 28));
        assertThat(fixed.getRollDay()).isEqualTo(31);
        assertThat(fixed.couponDate(-6)).isEqualTo(date(2023, 2, 28));
        assertThat(fixed.couponDate(1)).isEqualTo(date(2026, 8, 31));
        assertThat(fixed.couponDate(-4)).isEqualTo(date(2024, 2, 29));
    }

    @Test
    @DisplayName("A caller's Actual/365 inner day count counts E by actual days, even with a fixed length")
    void callersActualInnerDayCount() {
        final PeriodicSchedule regular = schedule(date(2020, 5, 15), date(2025, 5, 15)).build();
        final CouponPeriodDayCount counted = regular.couponPeriodDayCount(DayCounts.ACTUAL_365_FIXED,
            CouponPeriodDayCount.PeriodLength.COUNTED);
        final CouponPeriodDayCount fixed = regular.couponPeriodDayCount(DayCounts.ACTUAL_365_FIXED,
            CouponPeriodDayCount.PeriodLength.NOMINAL);
        final LocalDate settle = date(2023, 8, 10);

        // A = 87, E = 184 actual days, as in the regular period above
        assertThat(counted.yearFraction(settle, date(2023, 11, 15))).isCloseTo(97.0 / 368, within(TOLERANCE));
        // a fixed E applies only with a 30/360 inner day count, so this one is counted too
        assertThat(fixed.yearFraction(settle, date(2023, 11, 15))).isCloseTo(97.0 / 368, within(TOLERANCE));
        // a position never passes the end of its period: the last day of the period is 183/184 in
        assertThat(fixed.position(date(2023, 11, 14)) - fixed.position(date(2023, 5, 15)))
            .isCloseTo(183.0 / 184, within(TOLERANCE));
    }

    @Test
    @DisplayName("A grid counted back from a date: quarterly from 30 June on month ends")
    void gridFromAnAnchor() {
        final CouponPeriodDayCount dayCount = new CouponPeriodDayCount(date(2025, 6, 30), 3, 31,
            DayCounts.ACTUAL_ACTUAL_ICMA, CouponPeriodDayCount.PeriodLength.COUNTED);

        assertThat(dayCount.couponDate(-1)).isEqualTo(date(2025, 3, 31));
        assertThat(dayCount.couponDate(-2)).isEqualTo(date(2024, 12, 31));
        assertThat(dayCount.couponDate(1)).isEqualTo(date(2025, 9, 30));
        // 31 Mar 2025 to 15 May 2025 = 45 days of 91 (31 Mar to 30 Jun), so 46/91 of a quarter to 30 June
        assertThat(dayCount.yearFraction(date(2025, 5, 15), date(2025, 6, 30))).isCloseTo(46.0 / 91 / 4,
            within(TOLERANCE));
    }

    @Test
    @DisplayName("A short first period in its own length: A from the dated date over the first period's days")
    void shortFirstPeriodOwnLength() {
        // MSRB Rule G-33(b) on a short first period, A and E counted in that period from the dated date (F-006
        // requirements R-17): dated 10 June 2025, first coupon 1 December 2025, 30/360 by G-33(e), E counted.
        final PeriodicSchedule schedule = schedule(date(2025, 6, 10), date(2030, 12, 1)).build();
        final CouponPeriodDayCount own = schedule.couponPeriodDayCount(DayCounts.THIRTY_360_ISDA,
            CouponPeriodDayCount.PeriodLength.COUNTED, CouponPeriodDayCount.ShortFirstPeriod.OWN_LENGTH);
        assertThat(own.getOwnLengthFirstPeriodStart()).contains(date(2025, 6, 10));

        // E = 30*6 + (1 - 10) = 171 from 10 June to 1 December; A = 30*2 + (20 - 10) = 70 at 20 August, so the first
        // coupon is (171 - 70)/171 periods away, a year fraction of 101/342
        assertThat(own.yearFraction(date(2025, 8, 20), date(2025, 12, 1))).isCloseTo(101.0 / 342,
            within(TOLERANCE));
        // the whole first period is one period, and from the first coupon on the grid's 180-day periods count:
        // 1 December 2025 to 1 February 2026 is 60 days of 180
        assertThat(own.yearFraction(date(2025, 6, 10), date(2025, 12, 1))).isCloseTo(0.5, within(TOLERANCE));
        assertThat(own.yearFraction(date(2025, 8, 20), date(2026, 6, 1))).isCloseTo((1 + 101.0 / 171) / 2,
            within(TOLERANCE));
        assertThat(own.yearFraction(date(2025, 12, 1), date(2026, 2, 1))).isCloseTo(60.0 / 360,
            within(TOLERANCE));

        // In the quasi-coupon period, 1 June to 1 December 2025, 180 days, A = 79: (180 - 79)/180 periods
        final CouponPeriodDayCount quasi = schedule.couponPeriodDayCount(DayCounts.THIRTY_360_ISDA,
            CouponPeriodDayCount.PeriodLength.COUNTED, CouponPeriodDayCount.ShortFirstPeriod.QUASI_COUPON_PERIOD);
        assertThat(quasi.getOwnLengthFirstPeriodStart()).isEmpty();
        assertThat(quasi.yearFraction(date(2025, 8, 20), date(2025, 12, 1))).isCloseTo(101.0 / 360,
            within(TOLERANCE));
        final CouponPeriodDayCount byHand = quasi.withOwnLengthFirstPeriod(date(2025, 6, 10), date(2025, 12, 1));
        assertThat(own).isNotEqualTo(quasi).isEqualTo(byHand);
        assertThat(own.hashCode()).isEqualTo(byHand.hashCode());
        assertThat(own.toString()).contains("first period from 2025-06-10 to 2025-12-01");

        // A long first period is not short, so its own length does not apply: it is measured on the grid
        final PeriodicSchedule longFirst = schedule(date(2025, 3, 10), date(2030, 12, 1))
            .setFirstRegularDate(date(2025, 12, 1)).build();
        assertThat(longFirst.couponPeriodDayCount(DayCounts.THIRTY_360_ISDA, CouponPeriodDayCount.PeriodLength.COUNTED,
            CouponPeriodDayCount.ShortFirstPeriod.OWN_LENGTH).getOwnLengthFirstPeriodStart()).isEmpty();
    }

    @Test
    @DisplayName("A short first period ending off the grid, in its own length, is continuous at its end")
    void shortFirstPeriodOwnLengthOffTheGrid() {
        // The schedule design of #44 (L11 with OWN_LENGTH): dated 10 June 2025, an explicit first regular date
        // F = 15 August 2025 off the 1 June / 1 December grid, 30/360 by G-33(e), E counted. Before F the position is
        // pos(F) - 1 + A/E, E = days(10 June, 15 August) = 30*2 + 5 = 65; pos(F) is the grid's, 15 August being
        // 30*2 + 14 = 74 days into the 180-day period 1 June to 1 December 2025.
        final PeriodicSchedule schedule = schedule(date(2025, 6, 10), date(2030, 12, 1))
            .setFirstRegularDate(date(2025, 8, 15)).build();
        final CouponPeriodDayCount own = schedule.couponPeriodDayCount(DayCounts.THIRTY_360_ISDA,
            CouponPeriodDayCount.PeriodLength.COUNTED, CouponPeriodDayCount.ShortFirstPeriod.OWN_LENGTH);
        assertThat(own.getOwnLengthFirstPeriodStart()).contains(date(2025, 6, 10));
        assertThat(own.toString()).contains("first period from 2025-06-10 to 2025-08-15");

        // At 20 July A = 30 + 10 = 40, so F is (65 - 40)/65 = 25/65 periods away, a year fraction of 25/130
        assertThat(own.yearFraction(date(2025, 7, 20), date(2025, 8, 15))).isCloseTo(25.0 / 130,
            within(TOLERANCE));
        // the whole first period is one period, ending where the grid puts F
        assertThat(own.yearFraction(date(2025, 6, 10), date(2025, 8, 15))).isCloseTo(0.5, within(TOLERANCE));
        // continuous at F: the day before is 1/65 of a period, the day after 1/180, on the grid
        assertThat(own.yearFraction(date(2025, 8, 14), date(2025, 8, 15))).isCloseTo(1.0 / 130,
            within(TOLERANCE));
        assertThat(own.yearFraction(date(2025, 8, 15), date(2025, 8, 16))).isCloseTo(1.0 / 360,
            within(TOLERANCE));
        // the stub left over, 15 August to 1 December, is measured on the grid: 180 - 74 = 106 days of 180
        assertThat(own.yearFraction(date(2025, 8, 15), date(2025, 12, 1))).isCloseTo(106.0 / 360,
            within(TOLERANCE));
        // so from 20 July to 1 December: 25/65 + 106/180 periods
        assertThat(own.yearFraction(date(2025, 7, 20), date(2025, 12, 1)))
            .isCloseTo((25.0 / 65 + 106.0 / 180) / 2, within(TOLERANCE));

        // On the grid instead (QUASI_COUPON_PERIOD): 20 July is 30 + 19 = 49 days into the period, 15 August 74, so
        // 25 days of 180
        final CouponPeriodDayCount quasi = schedule.couponPeriodDayCount(DayCounts.THIRTY_360_ISDA,
            CouponPeriodDayCount.PeriodLength.COUNTED, CouponPeriodDayCount.ShortFirstPeriod.QUASI_COUPON_PERIOD);
        assertThat(quasi.yearFraction(date(2025, 7, 20), date(2025, 8, 15))).isCloseTo(25.0 / 360,
            within(TOLERANCE));
        assertThat(own).isEqualTo(quasi.withOwnLengthFirstPeriod(date(2025, 6, 10), date(2025, 8, 15)))
            .isNotEqualTo(quasi.withOwnLengthFirstPeriod(date(2025, 6, 10), date(2025, 12, 1)));
        assertThatIllegalArgumentException()
            .isThrownBy(() -> quasi.withOwnLengthFirstPeriod(date(2025, 6, 10), date(2025, 6, 10)))
            .withMessageContaining("firstPeriodEnd");
    }

    @Test
    @DisplayName("Equal by anchor, months, roll day, inner day count and length; arguments are checked")
    void equalityAndArguments() {
        final CouponPeriodDayCount one = new CouponPeriodDayCount(date(2025, 6, 30), 6, 31,
            DayCounts.THIRTY_360_ISDA, CouponPeriodDayCount.PeriodLength.NOMINAL);
        final CouponPeriodDayCount same = new CouponPeriodDayCount(date(2025, 6, 30), 6, 31,
            DayCounts.THIRTY_360_ISDA, CouponPeriodDayCount.PeriodLength.NOMINAL);
        final CouponPeriodDayCount other = new CouponPeriodDayCount(date(2025, 6, 30), 6, 31,
            DayCounts.THIRTY_360_ISDA, CouponPeriodDayCount.PeriodLength.COUNTED);

        assertThat(one).isEqualTo(same).hasSameHashCodeAs(same).isNotEqualTo(other);
        assertThat(one.toString()).contains("2025-06-30");
        assertThatIllegalArgumentException().isThrownBy(() -> new CouponPeriodDayCount(date(2025, 6, 30), 0, 31,
            DayCounts.THIRTY_360_ISDA, CouponPeriodDayCount.PeriodLength.NOMINAL)).withMessageContaining("months");
        assertThatIllegalArgumentException().isThrownBy(() -> new CouponPeriodDayCount(date(2025, 6, 15), 6, 30,
            DayCounts.THIRTY_360_ISDA, CouponPeriodDayCount.PeriodLength.NOMINAL)).withMessageContaining("anchor");
        assertThatIllegalArgumentException().isThrownBy(() -> PeriodicSchedule.builder()
            .setEffectiveDate(date(2025, 1, 1)).setTerminationDate(date(2025, 3, 1)).setPeriod(Period.ofWeeks(1))
            .build().couponPeriodDayCount(DayCounts.ACTUAL_360, CouponPeriodDayCount.PeriodLength.COUNTED))
            .withMessageContaining("months");
    }
}
