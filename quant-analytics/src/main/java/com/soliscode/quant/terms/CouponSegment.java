/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

/// A part of a leg's life with one coupon and one schedule (F-002 requirements R-10). A leg with a fixed and then a
/// floating coupon has two. A segment runs to the start of the next one, or to the leg's maturity.
///
/// @param startDate the date the segment starts.
/// @param coupon    what it pays.
/// @param schedule  its dates.
public record CouponSegment(LocalDate startDate, CouponTerms coupon, ScheduleTerms schedule) {

    /// Checks that the coupon can be paid on the schedule.
    ///
    /// @param startDate the date the segment starts.
    /// @param coupon    what it pays.
    /// @param schedule  its dates.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `period` if the coupon is periodic and the schedule's period is zero,
    ///         or as [CouponTerms#checkSchedule(ScheduleTerms)] does.
    public CouponSegment {
        Objects.requireNonNull(startDate, "startDate");
        Objects.requireNonNull(coupon, "coupon");
        Objects.requireNonNull(schedule, "schedule");
        if (coupon.timing() == CouponTiming.PERIODIC && schedule.period().isZero()) {
            throw new IllegalArgumentException("period: a periodic coupon needs a period longer than zero");
        }
        coupon.checkSchedule(schedule);
    }
}
