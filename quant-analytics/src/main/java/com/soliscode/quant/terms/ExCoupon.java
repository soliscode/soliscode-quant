/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

/// When a coupon goes ex-coupon, as its [ExCouponRule] gives it.
///
/// @param firstWithout the first settlement date without the coupon.
/// @param accrual      the accrued interest from that date.
public record ExCoupon(LocalDate firstWithout, ExAccrual accrual) {

    /// Checks the parts.
    ///
    /// @param firstWithout the first settlement date without the coupon.
    /// @param accrual      the accrued interest from that date.
    /// @throws NullPointerException if an argument is `null`.
    public ExCoupon {
        Objects.requireNonNull(firstWithout, "firstWithout");
        Objects.requireNonNull(accrual, "accrual");
    }
}
