/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/// What a [PrincipalTerms] makes a leg's repayments from. The [CashflowGenerator] makes it.
///
/// A pattern is written in the dates of the schedule, before any adjustment. [#scheduledDate(LocalDate)] and
/// [#paymentDate(LocalDate)] give the two dates of the payment for one.
///
/// @param notional              the leg's notional.
/// @param couponPeriods         the periods of its coupons, in order.
/// @param maturityDate          its maturity, before any adjustment.
/// @param redemptionDate        the date the redemption is scheduled on: the maturity, or the date the coupon due with
///                              it accrues to where that is another.
/// @param redemptionPaymentDate the date the redemption is paid.
public record PrincipalPeriods(double notional, List<CouponPeriod> couponPeriods, LocalDate maturityDate,
        LocalDate redemptionDate, LocalDate redemptionPaymentDate) {

    /// Checks the parts, and copies the periods.
    ///
    /// @param notional              the leg's notional.
    /// @param couponPeriods         the periods of its coupons, in order.
    /// @param maturityDate          its maturity, before any adjustment.
    /// @param redemptionDate        the date the redemption is scheduled on.
    /// @param redemptionPaymentDate the date the redemption is paid.
    /// @throws NullPointerException if an argument is `null`.
    public PrincipalPeriods {
        couponPeriods = List.copyOf(Objects.requireNonNull(couponPeriods, "couponPeriods"));
        Objects.requireNonNull(maturityDate, "maturityDate");
        Objects.requireNonNull(redemptionDate, "redemptionDate");
        Objects.requireNonNull(redemptionPaymentDate, "redemptionPaymentDate");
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

    private CouponPeriod couponPeriod(final LocalDate date) {
        return couponPeriods.stream().filter(period -> period.scheduled().getEndDate().equals(date)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("principal: " + date
                        + " is neither a coupon date nor the maturity"));
    }
}
