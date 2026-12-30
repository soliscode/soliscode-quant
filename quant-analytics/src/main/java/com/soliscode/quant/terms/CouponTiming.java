/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// Which periods a coupon is paid for: how the [CashflowGenerator] knows what to ask a [CouponTerms] for.
public enum CouponTiming {

    /// One coupon for each period of the segment's schedule.
    PERIODIC,

    /// One coupon, for the whole time from the segment's start to its end.
    AT_MATURITY,

    /// No coupon.
    NONE
}
