/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.guide;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.cashflows.FloatingInterestPayment;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.terms.CouponPeriod;
import com.soliscode.quant.terms.CouponTerms;

/// A coupon that accrues only on the days an index is inside a range: the worked example of the user guide's
/// `docs/user-guide/how-to/adding-an-instrument.md`, which gives this record whole.
///
/// @param index the index that is observed.
/// @param rate  the annual rate, as a decimal, earned on a day inside the range.
/// @param lower the lowest rate inside the range.
/// @param upper the highest rate inside the range.
/// @param basis the basis the interest accrues on, which must be simple interest.
public record RangeAccrualTerms(Symbol<RatePath> index, double rate, double lower, double upper,
        InterestRateBasis basis) implements CouponTerms {

    /// Checks the parts.
    public RangeAccrualTerms {
        Objects.requireNonNull(index, "index");
        Objects.requireNonNull(basis, "basis");
        if (!basis.getCompounding().equals(CompoundingMethod.SIMPLE)) {
            throw new IllegalArgumentException("basis must be simple interest: " + basis);
        }
        if (!Double.isFinite(rate)) {
            throw new IllegalArgumentException("rate must be finite: " + rate);
        }
        if (!Double.isFinite(lower)) {
            throw new IllegalArgumentException("lower must be finite: " + lower);
        }
        if (!Double.isFinite(upper) || upper < lower) {
            throw new IllegalArgumentException("upper must be finite and at least lower, " + lower + ": " + upper);
        }
    }

    @Override
    public InterestPayment coupon(final CouponPeriod period) {
        return new Coupon(this, period);
    }

    @Override
    public Optional<InterestRateBasis> rateBasis() {
        return Optional.of(basis);
    }

    /// The coupon of one period.
    private record Coupon(RangeAccrualTerms terms, CouponPeriod period) implements FloatingInterestPayment {

        @Override
        public double getCashAmount(final RatePath path, final double notional) {
            return interestTo(getAccrualEndDate(), path, notional);
        }

        @Override
        public double accruedInterest(final LocalDate settleDate, final RatePath path, final double notional) {
            return settleDate.isAfter(getAccrualEndDate()) ? 0.0 : interestTo(settleDate, path, notional);
        }

        /// The interest of the days from the period's start to a date, which is not counted itself.
        private double interestTo(final LocalDate end, final RatePath path, final double notional) {
            final LocalDate start = getAccrualStartDate();
            if (!end.isAfter(start)) {
                return 0.0;
            }
            int days = 0;
            int inside = 0;
            for (LocalDate day = start; day.isBefore(end); day = day.plusDays(1)) {
                final double observed = path.getAtDate(day);
                if (!Double.isFinite(observed)) {
                    throw new IllegalArgumentException("index: the rate on " + day + " is not finite: " + observed);
                }
                days++;
                if (observed >= terms.lower && observed <= terms.upper) {
                    inside++;
                }
            }
            final SchedulePeriod accrual = period.accrual();
            final double years = terms.basis.getDayCount().yearFraction(start, end, accrual.getRefStartDate(),
                    accrual.getRefEndDate(), accrual.getEndDate());
            return notional * (terms.rate * (years * inside / days));
        }

        /// The range limits what the coupon pays, so a value that counts it says that it took no option's value.
        @Override
        public boolean isLimited() {
            return true;
        }

        @Override
        public Symbol<RatePath> getBenchmarkRateSymbol() {
            return terms.index;
        }

        @Override
        public Collection<Symbol<?>> getScenarioSymbols() {
            return List.of(terms.index);
        }

        @Override
        public LocalDate getDate() {
            return period.paymentDate();
        }

        @Override
        public LocalDate getAccrualStartDate() {
            return period.accrual().getStartDate();
        }

        @Override
        public LocalDate getAccrualEndDate() {
            return period.accrual().getEndDate();
        }

        @Override
        public boolean hasExCouponDate() {
            return period.exCoupon().isPresent();
        }

        @Override
        public LocalDate getExCouponDate() {
            return period.exCouponDate().orElse(getAccrualEndDate());
        }
    }
}
