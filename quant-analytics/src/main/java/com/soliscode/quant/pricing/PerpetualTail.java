/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.calc.CompiledCashflows;

/// What follows the last cash flow of a perpetual instrument (F-002 requirements R-21, design section 6): the cash
/// flows scheduled after `cycleStart` and up to `last`, repeated without end.
///
/// With C the present value of the cycle's cash flows and g = D(cycleStart)/D(last) the growth over the cycle, the
/// tail is worth C/(g − 1). Where g is 1 or less the sum has no finite value, and neither does the instrument, unless
/// the cycle pays nothing or an option redeems it: a yield or spread quoted there is refused, and a solve keeps above
/// it.
///
/// It is exact for level payments discounted in regular coupon periods. Otherwise it takes every later cycle to have
/// the days of this one. A cycle of four years holds its leap day, so the tail leaves out only the leap days that
/// century years such as 2200 do not have, and the weekends that do not come round in four years. For an annual
/// coupon of 5% on Actual/365, per 100 of notional and settled in 2026, the error is about:
///
/// | Yield | Value | Discount time on Actual/365 | Discount time in coupon periods | Weekends count too |
/// |---|---|---|---|---|
/// | 5% | 100 | 1e-7 | 3e-6 | 1e-4 |
/// | 3% | 167 | 2e-6 | 9e-5 | 3e-3 |
/// | 1% | 500 | 2e-5 | 4e-3 | 0.3 |
///
/// Weekends count where interest follows the adjusted dates and the discount times do not, or where the discount time
/// is counted in business days. On a curve the tail repeats the forward rates of the cycle, whatever the curve's
/// compounding, and for a floating coupon it repeats the cycle's projections: what a rate path says of later years is
/// not used.
///
/// @param cycleStart the scheduled date after which the cycle starts.
/// @param last       the last scheduled date of the cash flows, on which the cycle ends.
public record PerpetualTail(LocalDate cycleStart, LocalDate last) {

    /// Checks the dates.
    ///
    /// @param cycleStart the scheduled date after which the cycle starts.
    /// @param last       the last scheduled date of the cash flows, on which the cycle ends.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException if `last` is not after `cycleStart`.
    public PerpetualTail {
        if (!Objects.requireNonNull(last, "last").isAfter(Objects.requireNonNull(cycleStart, "cycleStart"))) {
            throw new IllegalArgumentException("last " + last + " must be after cycleStart " + cycleStart);
        }
    }

    /// The cycle as the compiled walk takes it.
    CompiledCashflows.Cycle cycle() {
        return new CompiledCashflows.Cycle(cycleStart, last);
    }
}
