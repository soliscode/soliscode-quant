/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.soliscode.quant.cashflows.PrincipalPayment;

/// The notional repaid at par in equal amounts, on every coupon date from a first one.
///
/// @param first the date of the first repayment, before any adjustment: a coupon's date or the maturity.
public record EqualInstalments(LocalDate first) implements PrincipalTerms {

    /// Checks the date.
    ///
    /// @param first the date of the first repayment, before any adjustment.
    /// @throws NullPointerException if `first` is `null`.
    public EqualInstalments {
        Objects.requireNonNull(first, "first");
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming `principal` if `first` is neither a coupon's date nor the maturity.
    @Override
    public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
        // It refuses a date that is not the schedule's.
        periods.scheduledDate(first);
        final List<LocalDate> dates = new ArrayList<>();
        for (final CouponPeriod period : periods.couponPeriods()) {
            final LocalDate date = period.scheduled().getEndDate();
            if (!date.isBefore(first)) {
                dates.add(date);
            }
        }
        if (dates.isEmpty()) {
            // The first is a maturity that no coupon is due on.
            return List.of(Repayments.full(first, periods));
        }
        final double amount = periods.notional() / dates.size();
        final List<PrincipalPayment> payments = new ArrayList<>(dates.size());
        for (final LocalDate date : dates.subList(0, dates.size() - 1)) {
            payments.add(Repayments.partial(date, amount, periods));
        }
        payments.add(Repayments.full(dates.getLast(), periods));
        return payments;
    }

    @Override
    public boolean dependsOnCoupons() {
        return false;
    }
}
