/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.terms.CouponSegment;
import com.soliscode.quant.terms.CouponTerms;
import com.soliscode.quant.terms.CouponTiming;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.LegCashflows;

/// The leg of a swap that its par rate is of (F-002 design section 8.2), and the swap's legs at another rate of it.
///
/// @param legs   the swap's legs.
/// @param number the number of the leg, from 0.
/// @param linear whether what the leg pays is linear in its rate.
record SwapParRate(List<Leg> legs, int number, boolean linear) {

    /// Finds the leg: the first whose interest is certain and that can have another rate, or else the first that can
    /// have another rate.
    ///
    /// @param cashflows the legs' cash flows, in the legs' order.
    /// @return the leg, or empty if none can have another rate.
    static Optional<SwapParRate> of(final List<Leg> legs, final List<LegCashflows> cashflows) {
        Optional<SwapParRate> uncertain = Optional.empty();
        for (int i = 0; i < legs.size(); i++) {
            final List<Cashflow> interest = cashflows.get(i).schedule().stream()
                    .filter(flow -> !flow.isPrincipal()).toList();
            final long certain = interest.stream().filter(Cashflow::isCertain).count();
            if (!hasRate(legs.get(i)) || (certain != 0 && certain != interest.size())) {
                continue;
            }
            final SwapParRate found = new SwapParRate(legs, i, isLinear(legs.get(i)));
            if (certain != 0) {
                return Optional.of(found);
            }
            uncertain = uncertain.or(() -> Optional.of(found));
        }
        return uncertain;
    }

    /// The coupons of a leg, but for its segments with none.
    private static List<CouponTerms> coupons(final Leg leg) {
        return leg.coupons().stream().map(CouponSegment::coupon)
                .filter(coupon -> coupon.timing() != CouponTiming.NONE).toList();
    }

    private static boolean hasRate(final Leg leg) {
        final List<CouponTerms> coupons = coupons(leg);
        return !coupons.isEmpty() && coupons.stream().allMatch(coupon -> coupon.withRate(0.0).isPresent());
    }

    private static boolean isLinear(final Leg leg) {
        return !leg.principal().dependsOnCoupons() && coupons(leg).stream().allMatch(CouponTerms::isLinearInRate);
    }

    /// Returns the legs with this one at another rate.
    List<Leg> at(final double rate) {
        final Leg leg = legs.get(number);
        final List<CouponSegment> segments = leg.coupons().stream().map(segment -> segment.coupon().withRate(rate)
                .map(coupon -> new CouponSegment(segment.startDate(), coupon, segment.schedule()))
                .orElse(segment)).toList();
        final List<Leg> changed = new ArrayList<>(legs);
        changed.set(number, leg.toBuilder().setCoupons(segments).build());
        return List.copyOf(changed);
    }
}
