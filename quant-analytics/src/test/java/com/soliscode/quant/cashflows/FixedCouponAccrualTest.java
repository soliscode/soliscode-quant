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
package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.schedule.PeriodicSchedule;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// A fixed coupon's amount and accrued interest (F-006 design section 3.3). Under the default amount rule and accrual
/// (the default market convention) both are as before F-006: the rate times the day count's period fraction (ICMA Rule
/// 251.1, `RELEASES.md`'s T-0026 entry), and the amount times the share accrued. Under the coupon-period rule of the
/// US markets a regular period pays exactly R/M (SSCM and MSRB Rule G-33(b)(i)(B)'s "100 &middot; R/M") and an odd one
/// R times its accrual fraction; with an accrual day count of its own, accrued interest is R times that day count's
/// fraction: (A/E)&middot;(R/M) by the coupon-period measure, R &times; days / 360 under G-33(a). Each figure is days
/// counted by hand (checked with Python's `datetime`) times the rate, so the tolerance is 1e-13 on amounts per 100.
@DisplayName("Tests for FixedCoupon's amount rule and accrual day count")
class FixedCouponAccrualTest {

    private static final double TOLERANCE = 1e-13;
    private static final double RATE = 0.05;

    private static PeriodicSchedule schedule(final LocalDate start, final LocalDate firstRegular,
            final LocalDate end) {
        return PeriodicSchedule.builder().setEffectiveDate(start).setTerminationDate(end)
            .setPeriod(Period.ofMonths(6)).setFirstRegularDate(firstRegular).build();
    }

    /// The regular period 29 Feb 2024 to 31 Aug 2024 of an end-of-month bond, which 30/360 ISDA counts as 182 days.
    private static SchedulePeriod februaryPeriod() {
        final List<SchedulePeriod> periods = PeriodicSchedule.builder().setEffectiveDate(date(2023, 8, 31))
            .setTerminationDate(date(2026, 2, 28)).setPeriod(Period.ofMonths(6)).build().getPeriods();
        assertThat(periods.get(1).getStartDate()).isEqualTo(date(2024, 2, 29));
        return periods.get(1);
    }

    @Test
    @DisplayName("By default a coupon pays the rate times its day count fraction: 2.520548 on Actual/Actual (ISDA)")
    void defaultAmountIsTheDayCountFraction() {
        // RELEASES.md, T-0026: "a 5% semiannual coupon for 2023-07-01 to 2024-01-01" on Actual/Actual (ISDA), the
        // default basis. ISDA 4.16(b): 184 days in 2023 over 365, so 100 x 0.05 x 184/365 = 2.5205479452...
        // (T-0026's entry prints 2.520805, which this arithmetic does not give.)
        final SchedulePeriod period = PeriodicSchedule.builder().setEffectiveDate(date(2023, 7, 1))
            .setTerminationDate(date(2024, 1, 1)).setPeriod(Period.ofMonths(6)).build().getPeriods().get(0);
        final FixedCoupon coupon = new FixedCoupon(new FixedRate(RATE, InterestRateBases.DEFAULT), period);

        assertThat(coupon.getAmountRule()).isEqualTo(FixedCoupon.AmountRule.DAY_COUNT);
        assertThat(coupon.getCashAmount(100.0)).isCloseTo(5.0 * 184 / 365, within(TOLERANCE));
        // accrued interest reaches the amount at the end of the period, and is its share before: 1 Jul to 1 Oct is
        // 92 days of 184
        assertThat(coupon.accruedInterest(date(2024, 1, 1), 100.0)).isCloseTo(coupon.getCashAmount(100.0),
            within(TOLERANCE));
        assertThat(coupon.accruedInterest(date(2023, 10, 1), 100.0)).isCloseTo(5.0 * 184 / 365 * 92 / 184,
            within(TOLERANCE));
    }

    @Test
    @DisplayName("By default a 30/360 February period pays its 182 days; under the coupon-period rule exactly R/M")
    void regularPeriodUnderEachRule() {
        final SchedulePeriod period = februaryPeriod();
        final FixedRate rate = new FixedRate(RATE, InterestRateBases.US_MUNI_BOND);

        // the default: 100 x 0.05 x 182/360, and accrued at 10 Apr (30/360 ISDA: D1 = 29, D2 = 10, 41 days) is the
        // amount's share, 41/182 of it
        final FixedCoupon byDayCount = new FixedCoupon(rate, period);
        assertThat(byDayCount.getAccrualDayCount()).isEqualTo(DayCounts.THIRTY_360_ISDA);
        assertThat(byDayCount.getCashAmount(100.0)).isCloseTo(5.0 * 182 / 360, within(TOLERANCE));
        assertThat(byDayCount.accruedInterest(date(2024, 8, 31), 100.0)).isCloseTo(5.0 * 182 / 360,
            within(TOLERANCE));

        // the rule the US markets' discount time in coupon periods gives their coupons: 100 x 0.05 / 2 = 2.5
        final FixedCoupon byCouponPeriods = new FixedCoupon(rate, period, Optional.empty(),
            DayCounts.THIRTY_360_ISDA, FixedCoupon.AmountRule.COUPON_PERIODS);
        assertThat(byCouponPeriods.getCashAmount(100.0)).isCloseTo(2.5, within(TOLERANCE));
    }

    @Test
    @DisplayName("G-33(a): a municipal coupon accrues R x days / 360, not (A/E)(R/M)")
    void municipalAccrual() {
        final FixedCoupon coupon = new FixedCoupon(new FixedRate(RATE, InterestRateBases.US_MUNI_BOND),
            februaryPeriod(), Optional.empty(), DayCounts.THIRTY_360_ISDA, FixedCoupon.AmountRule.COUPON_PERIODS);

        // "Rate x Par x days / days in year": 0.05 x 100 x 41 / 360; (A/E)(R/M) would be 41/182 x 2.5
        assertThat(coupon.accruedInterest(date(2024, 4, 10), 100.0)).isCloseTo(5.0 * 41 / 360, within(TOLERANCE));
        assertThat(coupon.accruedInterest(date(2024, 4, 10), 100.0)).isNotCloseTo(2.5 * 41 / 182, within(1e-3));
        assertThat(coupon.getCashAmount(100.0)).isCloseTo(2.5, within(TOLERANCE));
        // before the period, and after it, nothing has accrued
        assertThat(coupon.accruedInterest(date(2024, 2, 28), 100.0)).isZero();
        assertThat(coupon.accruedInterest(date(2024, 9, 1), 100.0)).isZero();
    }

    @Test
    @DisplayName("SSCM: a short first coupon is prorated by days over its quasi-coupon period, and accrues so")
    void shortFirstCouponByCouponPeriods() {
        final PeriodicSchedule schedule = schedule(date(2023, 3, 1), date(2023, 5, 15), date(2025, 5, 15));
        final DayCount measure = schedule.couponPeriodDayCount(DayCounts.ACTUAL_ACTUAL_ICMA,
            CouponPeriodDayCount.PeriodLength.COUNTED);
        final FixedCoupon coupon = new FixedCoupon(new FixedRate(RATE, InterestRateBases.US_TREASURY_BOND),
            schedule.getPeriods().get(0), Optional.empty(), measure, FixedCoupon.AmountRule.COUPON_PERIODS);

        // "100 (C/f) (days in odd period / E)": 1 Mar to 15 May 2023 = 75 days, E = 15 Nov 2022 to 15 May 2023 = 181
        assertThat(coupon.getCashAmount(100.0)).isCloseTo(2.5 * 75 / 181, within(TOLERANCE));
        // accrued from the dated date: 1 Mar to 1 Apr = 31 days, (31/181) x 2.5
        assertThat(coupon.accruedInterest(date(2023, 4, 1), 100.0)).isCloseTo(2.5 * 31 / 181, within(TOLERANCE));
    }

    @Test
    @DisplayName("SSCM: a long first coupon accrues across each quasi-coupon period")
    void longFirstCouponByCouponPeriods() {
        final PeriodicSchedule schedule = schedule(date(2022, 10, 1), date(2023, 5, 15), date(2025, 5, 15));
        final DayCount measure = schedule.couponPeriodDayCount(DayCounts.ACTUAL_ACTUAL_ICMA,
            CouponPeriodDayCount.PeriodLength.COUNTED);
        final FixedCoupon coupon = new FixedCoupon(new FixedRate(RATE, InterestRateBases.US_TREASURY_BOND),
            schedule.getPeriods().get(0), Optional.empty(), measure, FixedCoupon.AmountRule.COUPON_PERIODS);

        // 1 Oct to 15 Nov 2022 = 45 of 184 days, then the whole period 15 Nov 2022 to 15 May 2023: 2.5 x (45/184 + 1)
        assertThat(coupon.getCashAmount(100.0)).isCloseTo(2.5 * (45.0 / 184 + 1), within(TOLERANCE));
        // accrued to 1 Jan 2023: 45/184 of the first quasi-coupon period and 47/181 of the second
        assertThat(coupon.accruedInterest(date(2023, 1, 1), 100.0)).isCloseTo(2.5 * (45.0 / 184 + 47.0 / 181),
            within(TOLERANCE));
    }

    @Test
    @DisplayName("A coupon of a date range pays the rate times its day count fraction, as before")
    void dateRangeCoupon() {
        // 30/360 ISDA, 31 Jan to 31 Mar 2025 = 60 days: 100 x 0.05 x 60/360; 31 Jan to 15 Feb = 15 days
        final FixedCoupon coupon = new FixedCoupon(new FixedRate(RATE, InterestRateBases.US_MUNI_BOND),
            date(2025, 1, 31), date(2025, 3, 31));
        assertThat(coupon.getCashAmount(100.0)).isCloseTo(5.0 * 60 / 360, within(TOLERANCE));
        assertThat(coupon.accruedInterest(date(2025, 2, 15), 100.0)).isCloseTo(5.0 * 15 / 360, within(TOLERANCE));

        // with an accrual day count of its own the amount stays the rate's; accrued is 15 actual days over 365
        final FixedCoupon actual = new FixedCoupon(new FixedRate(RATE, InterestRateBases.US_MUNI_BOND),
            date(2025, 1, 31), date(2025, 3, 31), DayCounts.ACTUAL_365_FIXED);
        assertThat(actual.getCashAmount(100.0)).isCloseTo(5.0 * 60 / 360, within(TOLERANCE));
        assertThat(actual.accruedInterest(date(2025, 2, 15), 100.0)).isCloseTo(5.0 * 15 / 365, within(TOLERANCE));
        assertThat(actual.getAccrualDayCount()).isEqualTo(DayCounts.ACTUAL_365_FIXED);
    }
}
