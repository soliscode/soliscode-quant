/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.time.Period;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;

/// The equality of [MarketConvention] and [ZeroCouponConvention], by the contract of [Object#equals(Object)]: two
/// conventions are equal when every parameter is, so changing any one parameter alone makes them unequal.
class ConventionEqualityTest {

    private static final SolverConfig SOLVER = new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-9, 200, -0.5, 1.0);

    private static final ZeroCouponConvention ZEROS = ZeroCouponConvention.builder()
        .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
        .setFrequency(Frequency.SEMIANNUAL)
        .setCompounding(CompoundingMethod.PERIODIC)
        .setPeriodDayCount(DayCounts.ACTUAL_ACTUAL_ICMA)
        .setFinalPeriodCompounding(CompoundingMethod.SIMPLE)
        .setShortTerm(Period.ofYears(1), YieldBasisRule.actualOverY(CompoundingMethod.SIMPLE_FRACTION))
        .build();

    /// A convention with every parameter set away from its default.
    private static final MarketConvention FULL = MarketConvention.builder()
        .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
        .setPeriodLength(CouponPeriodDayCount.PeriodLength.NOMINAL)
        .setShortFirstPeriod(CouponPeriodDayCount.ShortFirstPeriod.OWN_LENGTH)
        .setMonthEndDayCount(DayCounts.THIRTY_360_PSA)
        .setFinalPeriodCompounding(CompoundingMethod.SIMPLE)
        .setFinalPeriodDayCount(DayCounts.ACTUAL_365_FIXED)
        .setFinalPeriodStart(MarketConvention.FinalPeriodStart.ONE_PAYMENT_DATE_REMAINS)
        .setAccrualDayCount(DayCounts.THIRTY_360_ISDA)
        .setDiscountTo(MarketConvention.DiscountTo.SCHEDULED_DATE)
        .setNoticeAfterTradeDays(1)
        .setInterestAtMaturityBasis(YieldBasisRule.fromIssueDate(CompoundingMethod.SIMPLE))
        .setInterestAtMaturityAccrualCompounding(CompoundingMethod.SIMPLE)
        .setZeroCouponConvention(ZEROS)
        .setYieldSolverConfig(SOLVER)
        .build();

    @Test
    @DisplayName("A market convention differs from one that changes any one parameter")
    void marketConventionParameters() {
        final MarketConvention[] variants = {
            FULL.toBuilder().setDiscountTime(MarketConvention.DiscountTime.YEAR_FRACTION).build(),
            FULL.toBuilder().setPeriodLength(CouponPeriodDayCount.PeriodLength.COUNTED).build(),
            FULL.toBuilder().setShortFirstPeriod(CouponPeriodDayCount.ShortFirstPeriod.QUASI_COUPON_PERIOD).build(),
            FULL.toBuilder().clearMonthEndDayCount().build(),
            FULL.toBuilder().clearFinalPeriodCompounding().build(),
            FULL.toBuilder().clearFinalPeriodDayCount().build(),
            FULL.toBuilder().setFinalPeriodDayCount(DayCounts.ACTUAL_360).build(),
            FULL.toBuilder().setFinalPeriodStart(MarketConvention.FinalPeriodStart.LAST_REGULAR_DATE).build(),
            FULL.toBuilder().setDiscountTo(MarketConvention.DiscountTo.SCHEDULED_EXCEPT_REDEMPTION).build(),
            FULL.toBuilder().setAccrualDayCount(DayCounts.THIRTY_360_PSA).build(),
            FULL.toBuilder().setDiscountTo(MarketConvention.DiscountTo.PAYMENT_DATE).build(),
            FULL.toBuilder().setNoticeAfterTradeDays(2).build(),
            FULL.toBuilder().clearInterestAtMaturityBasis().build(),
            FULL.toBuilder().clearInterestAtMaturityAccrualCompounding().build(),
            FULL.toBuilder().setZeroCouponConvention(ZeroCouponConvention.DEFAULT).build(),
            FULL.toBuilder().clearYieldSolverConfig().build(),
        };

        assertThat(FULL.toBuilder().build()).isEqualTo(FULL).hasSameHashCodeAs(FULL);
        assertThat(FULL).isNotEqualTo("a convention");
        for (final MarketConvention variant : variants) {
            assertThat(variant).isNotEqualTo(FULL);
            assertThat(FULL).isNotEqualTo(variant);
        }
    }

    @Test
    @DisplayName("The accrual alone tells apart two conventions with no accrual day count")
    void accrualAlone() {
        final MarketConvention couponDayCount = FULL.toBuilder().setAccrualByCouponDayCount().build();
        final MarketConvention periodFraction = FULL.toBuilder().setAccrualByCouponPeriodFraction().build();

        assertThat(couponDayCount.getAccrualDayCount()).isEqualTo(periodFraction.getAccrualDayCount());
        assertThat(couponDayCount).isNotEqualTo(periodFraction);
    }

    @Test
    @DisplayName("Two yield solver configurations are the same only when every setting is")
    void solverConfigSettings() {
        final SolverConfig[] variants = {
            new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-12, 1e-9, 200, -0.5, 1.0),
            new SolverConfig(SolverMethod.BRENT, 1e-10, 1e-9, 200, -0.5, 1.0),
            new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-8, 200, -0.5, 1.0),
            new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-9, 100, -0.5, 1.0),
            new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-9, 200, -0.4, 1.0),
            new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-9, 200, -0.5, 2.0),
        };

        assertThat(FULL.toBuilder().setYieldSolverConfig(
            new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-9, 200, -0.5, 1.0)).build()).isEqualTo(FULL);
        for (final SolverConfig variant : variants) {
            assertThat(FULL.toBuilder().setYieldSolverConfig(variant).build()).isNotEqualTo(FULL);
        }
        final MarketConvention none = FULL.toBuilder().clearYieldSolverConfig().build();
        assertThat(none.toBuilder().build()).isEqualTo(none);
        assertThat(none).isNotEqualTo(FULL);
    }

    @Test
    @DisplayName("A zero-coupon convention differs from one that changes any one parameter")
    void zeroCouponConventionParameters() {
        final ZeroCouponConvention[] variants = {
            ZEROS.toBuilder().setDiscountTime(MarketConvention.DiscountTime.YEAR_FRACTION).build(),
            ZEROS.toBuilder().setFrequency(Frequency.ANNUAL).build(),
            ZEROS.toBuilder().clearCompounding().build(),
            ZEROS.toBuilder().clearPeriodDayCount().build(),
            ZEROS.toBuilder().clearFinalPeriodCompounding().build(),
            ZEROS.toBuilder()
                .setShortTerm(Period.ofMonths(6), YieldBasisRule.actualOverY(CompoundingMethod.SIMPLE_FRACTION))
                .build(),
            ZEROS.toBuilder()
                .setShortTerm(Period.ofYears(1), YieldBasisRule.actualOverY(CompoundingMethod.SIMPLE))
                .build(),
        };

        assertThat(ZEROS.toBuilder().build()).isEqualTo(ZEROS).hasSameHashCodeAs(ZEROS);
        assertThat(ZEROS).isNotEqualTo("a convention");
        for (final ZeroCouponConvention variant : variants) {
            assertThat(variant).isNotEqualTo(ZEROS);
            assertThat(ZEROS).isNotEqualTo(variant);
        }
    }
}
