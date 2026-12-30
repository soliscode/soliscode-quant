/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import com.soliscode.quant.cashflows.InterestPayment;

/// What a [PrincipalTerms] makes a leg's repayments from. The [CashflowGenerator] makes it.
///
/// A pattern is written in the dates of the schedule, before any adjustment. [#scheduledDate(LocalDate)] and
/// [#paymentDate(LocalDate)] give the two dates of the payment for one.
///
/// @param notional              the leg's notional.
/// @param couponPeriods         the periods of its coupons, in order.
/// @param coupons               the coupon of each period.
/// @param maturityDate          its maturity, before any adjustment.
/// @param redemptionDate        the date the redemption is scheduled on: the maturity, or the date the coupon due with
///                              it accrues to where that is another.
/// @param redemptionPaymentDate the date the redemption is paid.
public record PrincipalPeriods(double notional, List<CouponPeriod> couponPeriods, List<InterestPayment> coupons,
        LocalDate maturityDate, LocalDate redemptionDate, LocalDate redemptionPaymentDate) {

    /// Checks the parts, and copies the periods.
    ///
    /// @param notional              the leg's notional.
    /// @param couponPeriods         the periods of its coupons, in order.
    /// @param coupons               the coupon of each period.
    /// @param maturityDate          its maturity, before any adjustment.
    /// @param redemptionDate        the date the redemption is scheduled on.
    /// @param redemptionPaymentDate the date the redemption is paid.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `coupons` if there is not one for each period, or `notional`
    ///         if it is 0 or not finite.
    public PrincipalPeriods {
        couponPeriods = List.copyOf(Objects.requireNonNull(couponPeriods, "couponPeriods"));
        coupons = List.copyOf(Objects.requireNonNull(coupons, "coupons"));
        Objects.requireNonNull(maturityDate, "maturityDate");
        Objects.requireNonNull(redemptionDate, "redemptionDate");
        Objects.requireNonNull(redemptionPaymentDate, "redemptionPaymentDate");
        if (notional == 0.0 || !Double.isFinite(notional)) {
            throw new IllegalArgumentException("notional must be finite and not 0: " + notional);
        }
        if (coupons.size() != couponPeriods.size()) {
            throw new IllegalArgumentException("coupons: there are " + coupons.size() + ", for "
                    + couponPeriods.size() + " couponPeriods");
        }
    }

    /// Returns the date that a repayment is scheduled on: the date the coupon due with it accrues to, so that the
    /// coupon is on the notional before it.
    ///
    /// @param date a coupon's date or the maturity, before any adjustment.
    /// @return the scheduled date.
    /// @throws IllegalArgumentException if the date is neither, naming it.
    public LocalDate scheduledDate(final LocalDate date) {
        return date.equals(maturityDate) ? redemptionDate : couponPeriod(date).accrual().getEndDate();
    }

    /// Returns the date that a repayment is paid. At the maturity it is the redemption's, which may differ from the
    /// last coupon's.
    ///
    /// @param date a coupon's date or the maturity, before any adjustment.
    /// @return the payment date.
    /// @throws IllegalArgumentException if the date is neither, naming it.
    public LocalDate paymentDate(final LocalDate date) {
        return date.equals(maturityDate) ? redemptionPaymentDate : couponPeriod(date).paymentDate();
    }

    /// The period that ends on a date, by bisection, since the periods are in order.
    private CouponPeriod couponPeriod(final LocalDate date) {
        int low = 0;
        int high = couponPeriods.size();
        while (low < high) {
            final int middle = (low + high) >>> 1;
            if (couponPeriods.get(middle).scheduled().getEndDate().isBefore(date)) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        if (low == couponPeriods.size() || !couponPeriods.get(low).scheduled().getEndDate().equals(date)) {
            throw new IllegalArgumentException("principal: " + date + " is neither a coupon date nor the maturity");
        }
        return couponPeriods.get(low);
    }
}
