/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.daycount;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.daycount.CouponPeriodDayCount.PeriodLength;

import static org.assertj.core.api.Assertions.assertThat;

/// The equality of [CouponPeriodDayCount], by the contract of [Object#equals(Object)]: two counts are equal when
/// their grid (anchor, months, roll day), inner day count, period length and first period are, so changing any one
/// alone makes them unequal.
class CouponPeriodDayCountEqualityTest {

    /// The end of February is on the grid of every roll day from 28 to 31.
    private static final LocalDate ANCHOR = LocalDate.of(2025, 2, 28);

    private static final CouponPeriodDayCount COUNT = new CouponPeriodDayCount(ANCHOR, 6, 31,
        DayCounts.THIRTY_360_ISDA, PeriodLength.COUNTED);

    @Test
    @DisplayName("A coupon-period day count differs from one that changes any one parameter")
    void everyParameter() {
        final CouponPeriodDayCount[] variants = {
            new CouponPeriodDayCount(LocalDate.of(2025, 8, 31), 6, 31, DayCounts.THIRTY_360_ISDA,
                PeriodLength.COUNTED),
            new CouponPeriodDayCount(ANCHOR, 3, 31, DayCounts.THIRTY_360_ISDA, PeriodLength.COUNTED),
            new CouponPeriodDayCount(ANCHOR, 6, 30, DayCounts.THIRTY_360_ISDA, PeriodLength.COUNTED),
            new CouponPeriodDayCount(ANCHOR, 6, 31, DayCounts.ACTUAL_ACTUAL_ICMA, PeriodLength.COUNTED),
            new CouponPeriodDayCount(ANCHOR, 6, 31, DayCounts.THIRTY_360_ISDA, PeriodLength.NOMINAL),
            COUNT.withOwnLengthFirstPeriod(LocalDate.of(2025, 1, 15), ANCHOR),
        };

        assertThat(new CouponPeriodDayCount(ANCHOR, 6, 31, DayCounts.THIRTY_360_ISDA, PeriodLength.COUNTED))
            .isEqualTo(COUNT).hasSameHashCodeAs(COUNT);
        assertThat(COUNT.withOwnLengthFirstPeriod(LocalDate.of(2025, 1, 15), ANCHOR))
            .isEqualTo(COUNT.withOwnLengthFirstPeriod(LocalDate.of(2025, 1, 15), ANCHOR));
        assertThat(COUNT).isNotEqualTo(DayCounts.THIRTY_360_ISDA);
        for (final CouponPeriodDayCount variant : variants) {
            assertThat(variant).isNotEqualTo(COUNT);
            assertThat(COUNT).isNotEqualTo(variant);
        }
    }
}
