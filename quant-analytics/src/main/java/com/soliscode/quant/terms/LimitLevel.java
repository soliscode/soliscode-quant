/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// Where the cap and the floor of a floating coupon act (F-002 requirements R-11). A floor on each day's rate is worth
/// more than one on the period's, so the terms of a note say which it is.
public enum LimitLevel {

    /// On each rate of the index, before the multiplier and the spread.
    INDEX_DAILY,

    /// On each rate of the index times the multiplier plus the spread, as a Treasury floating-rate note's floor of 0%
    /// is (31 CFR 356 Appendix B, I.C.3).
    RATE_DAILY,

    /// On the period's rate: the multiplier times what was observed over the period, plus the spread.
    PERIOD_RATE,

    /// On the period's amount, as Italy's CCTeu pays nothing for a coupon that would be negative. It gives the amount
    /// that [#PERIOD_RATE] gives, and says that the terms state the limit on the amount.
    COUPON;

    /// Returns whether the limits act on each rate that is observed, and not on the whole period's.
    ///
    /// @return `true` for [#INDEX_DAILY] and [#RATE_DAILY].
    public boolean isDaily() {
        return this == INDEX_DAILY || this == RATE_DAILY;
    }
}
