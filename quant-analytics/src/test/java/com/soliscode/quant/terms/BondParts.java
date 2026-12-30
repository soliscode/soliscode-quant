/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import com.soliscode.quant.instrument.Bond;

/// The parts of a bond's terms that the tests read, for a bond with one coupon.
public final class BondParts {

    private BondParts() {
    }

    /// Returns the bond's periodic fixed coupon.
    public static FixedCouponTerms fixedCoupon(final Bond bond) {
        return (FixedCouponTerms) segment(bond).coupon();
    }

    /// Returns the schedule of the bond's coupon.
    public static ScheduleTerms schedule(final Bond bond) {
        return segment(bond).schedule();
    }

    private static CouponSegment segment(final Bond bond) {
        return bond.getTerms().leg().coupons().getFirst();
    }
}
