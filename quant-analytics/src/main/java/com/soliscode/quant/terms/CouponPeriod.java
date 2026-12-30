/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.schedule.SchedulePeriod;

/// One period that a [CouponTerms] makes a coupon for. The [CashflowGenerator] makes it.
///
/// @param scheduled    the period of the schedule, on the dates before any adjustment.
/// @param accrual      the period interest accrues over. Its dates are the scheduled ones, or the adjusted ones where
///                     interest follows them, and its adjusted end date is the payment date, the lag included.
/// @param exCoupon     when the coupon goes ex-coupon, if it does before it is due.
/// @param regularDates the starts and ends of the regular periods of the segment, in order.
/// @param first        whether it is the leg's first coupon.
/// @param last         whether it is the leg's last coupon.
public record CouponPeriod(SchedulePeriod scheduled, SchedulePeriod accrual, Optional<ExCoupon> exCoupon,
        List<LocalDate> regularDates, boolean first, boolean last) {

    /// Checks the parts, and copies the regular dates.
    ///
    /// @param scheduled    the period of the schedule.
    /// @param accrual      the period interest accrues over.
    /// @param exCoupon     when the coupon goes ex-coupon, if it does.
    /// @param regularDates the starts and ends of the regular periods of the segment, in order.
    /// @param first        whether it is the leg's first coupon.
    /// @param last         whether it is the leg's last coupon.
    /// @throws NullPointerException if an argument is `null`.
    public CouponPeriod {
        Objects.requireNonNull(scheduled, "scheduled");
        Objects.requireNonNull(accrual, "accrual");
        Objects.requireNonNull(exCoupon, "exCoupon");
        regularDates = List.copyOf(Objects.requireNonNull(regularDates, "regularDates"));
    }

    /// Returns the date the coupon is paid.
    ///
    /// @return the payment date.
    public LocalDate paymentDate() {
        return accrual.getAdjustedEndDate();
    }

    /// Returns the first settlement date without the coupon, as a
    /// [com.soliscode.quant.cashflows.FixedCoupon] takes it.
    ///
    /// @return the date, or empty if the coupon does not go ex-coupon before it is due.
    public Optional<LocalDate> exCouponDate() {
        return exCoupon.map(ExCoupon::firstWithout);
    }

    /// Returns the period's parts, with the regular dates counted and not listed: a long leg's periods share them.
    @Override
    public String toString() {
        return "CouponPeriod[scheduled=" + scheduled + ", accrual=" + accrual + ", exCoupon=" + exCoupon
                + ", regularDates=" + regularDates.size() + " dates, first=" + first + ", last=" + last + "]";
    }
}
