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
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// A floating coupon's amount and accrued interest (T-0028). A quarterly coupon on Actual/360 simple interest, the
/// money-market basis of a floating-rate note (ISDA 2006 Definitions, Section 4.16(e)), pays the notional times its
/// rate times the days of the period over 360, and accrues the same over the days to settlement. The rate is a
/// constant benchmark of 4% plus a 1% spread, so 5%. Each figure is days counted by hand (checked with Python's
/// `datetime`) times the rate, so the tolerance is 1e-12 on amounts per 100.
@DisplayName("Tests for FloatingCoupon's amount and accrued interest")
class FloatingCouponTest {

    private static final double TOLERANCE = 1e-12;
    private static final double NOTIONAL = 100.0;
    private static final InterestRateBasis MONEY_MARKET =
        new InterestRateBasis(DayCounts.ACTUAL_360, CompoundingMethod.SIMPLE, Frequency.QUARTERLY);
    private static final RatePath BENCHMARK = new ConstantRatePath(0.04, InterestRateBases.DEFAULT, 0.25);
    private static final LocalDate START = date(2026, 1, 15);
    private static final LocalDate END = date(2026, 4, 15);

    private static FloatingCoupon coupon() {
        FloatingRate rate = new FloatingRate("SOFR", 1.0, 0.01, MONEY_MARKET, Frequency.QUARTERLY,
            Optional.empty(), Optional.empty());
        return new FloatingCoupon(rate, new SchedulePeriod(START, END, START, END, PeriodLength.REGULAR));
    }

    @Test
    @DisplayName("The coupon pays the rate over the period's actual days over 360")
    void amountIsTheRateOverActualDaysOver360() {
        // 15 January to 15 April 2026 is 90 days: 100 x 0.05 x 90 / 360 = 1.25.
        assertThat(coupon().getCashAmount(BENCHMARK, NOTIONAL)).isCloseTo(1.25, within(TOLERANCE));
    }

    @Test
    @DisplayName("Accrued interest is the rate over the actual days accrued over 360, not the share of the period")
    void accruedInterestUsesTheYearFractionToSettlement() {
        // 15 January to 14 February 2026 is 30 days: 100 x 0.05 x 30 / 360 = 0.41666..., a third of the coupon. The
        // share of the period, 30 / 90, taken as a year fraction gives 100 x 0.05 / 3 = 1.6666..., four times as much.
        assertThat(coupon().accruedInterest(date(2026, 2, 14), BENCHMARK, NOTIONAL))
            .isCloseTo(5.0 * 30 / 360, within(TOLERANCE));
    }

    @Test
    @DisplayName("Accrued interest is the whole coupon at the period's end and nothing at its start")
    void accruedInterestAtThePeriodsEnds() {
        assertThat(coupon().accruedInterest(START, BENCHMARK, NOTIONAL)).isCloseTo(0.0, within(TOLERANCE));
        assertThat(coupon().accruedInterest(END, BENCHMARK, NOTIONAL)).isCloseTo(1.25, within(TOLERANCE));
    }
}
