/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import com.soliscode.quant.cashflows.InterestPayment;

/// No interest (F-002 requirements R-09): a zero-coupon bond, a bill, or the first years of a bond whose coupons start
/// later. The schedule's period is not used, and may be `Period.ZERO`.
public record NoCoupon() implements CouponTerms {

    @Override
    public CouponTiming timing() {
        return CouponTiming.NONE;
    }

    /// Makes no coupon: the generator does not ask for one.
    ///
    /// @throws UnsupportedOperationException always.
    @Override
    public InterestPayment coupon(final CouponPeriod period) {
        throw new UnsupportedOperationException("a leg with no coupon has none for " + period);
    }
}
