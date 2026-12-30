/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.List;
import java.util.Optional;

import com.soliscode.quant.cashflows.FloatingCoupon;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.time.Frequency;

/// A coupon of the tests' own, as a caller may make one: fixed, but that the last period's follows an index plus 1%.
///
/// @param fixed    the coupon of every period but the last.
/// @param indexKey the key of the index's rate path in a scenario.
public record FloatingLastCoupon(CouponTerms fixed, String indexKey) implements CouponTerms {

    /// Returns a bond like another, with its last coupon on an index.
    ///
    /// @param bond     a bond with one fixed coupon.
    /// @param indexKey the key of the index's rate path in a scenario.
    /// @return the bond.
    public static Bond of(final Bond bond, final String indexKey) {
        final BondTerms terms = bond.getTerms();
        final CouponSegment segment = terms.leg().coupons().getFirst();
        final CouponTerms coupon = new FloatingLastCoupon(segment.coupon(), indexKey);
        return Bond.of(terms.toBuilder().setLeg(terms.leg().toBuilder().setCoupons(
                List.of(new CouponSegment(segment.startDate(), coupon, segment.schedule()))).build()).build());
    }

    @Override
    public InterestPayment coupon(final CouponPeriod period) {
        if (!period.last()) {
            return fixed.coupon(period);
        }
        final FloatingRate rate = new FloatingRate(indexKey, 1.0, 0.01, InterestRateBases.DEFAULT,
                Frequency.SEMIANNUAL, Optional.empty(), Optional.empty());
        return new FloatingCoupon(rate, period.accrual(), period.exCouponDate());
    }
}
