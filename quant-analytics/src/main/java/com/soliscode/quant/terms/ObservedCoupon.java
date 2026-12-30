/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import com.soliscode.quant.cashflows.FloatingInterestPayment;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.schedule.SchedulePeriod;

/// The coupon of one period of [FloatingCouponTerms].
///
/// @param terms  the coupon's terms.
/// @param period its period.
/// @param years  the period's length on the coupon's day count.
record ObservedCoupon(FloatingCouponTerms terms, CouponPeriod period, double years)
        implements FloatingInterestPayment {

    @Override
    public LocalDate getDate() {
        return period.paymentDate();
    }

    @Override
    public double getCashAmount(final RatePath benchmarkRatePath, final double notional) {
        final double rate = terms.observation().periodRate(benchmarkRatePath, terms.rate(), terms.basis(), period);
        return notional * interest(rate, years);
    }

    /// The interest from the period's start to settlement, 0 outside the period.
    @Override
    public double accruedInterest(final LocalDate settleDate, final RatePath benchmarkRatePath,
            final double notional) {
        final SchedulePeriod accrual = period.accrual();
        if (!settleDate.isAfter(accrual.getStartDate()) || settleDate.isAfter(accrual.getEndDate())) {
            return 0.0;
        }
        final double rate = terms.observation().accruedRate(benchmarkRatePath, terms.rate(), terms.basis(), period,
                settleDate);
        return notional * interest(rate, terms.basis().getDayCount().yearFraction(accrual.getStartDate(), settleDate,
                accrual.getRefStartDate(), accrual.getRefEndDate(), accrual.getEndDate()));
    }

    /// The interest on 1 at a rate observed. A rate that takes the notional to nothing or below is refused, as a fixed
    /// coupon's is: compounded over some times it would still give a number.
    private double interest(final double rate, final double elapsed) {
        if (!terms.basis().allowsRate(rate, elapsed)) {
            throw new IllegalArgumentException("rate: " + rate + ", from the index " + terms.rate().index().getKey()
                    + ", takes the notional to nothing or beyond over " + elapsed + " years of the coupon from "
                    + getAccrualStartDate() + " to " + getAccrualEndDate());
        }
        return terms.basis().accrualFactor(rate, elapsed);
    }

    @Override
    public Symbol<RatePath> getBenchmarkRateSymbol() {
        return terms.rate().index();
    }

    @Override
    public Collection<Symbol<?>> getScenarioSymbols() {
        return List.of(terms.rate().index());
    }

    @Override
    public boolean isLimited() {
        return terms.rate().isLimited();
    }

    @Override
    public boolean hasExCouponDate() {
        return period.exCoupon().isPresent();
    }

    @Override
    public LocalDate getExCouponDate() {
        return period.exCouponDate().orElse(getAccrualEndDate());
    }

    @Override
    public LocalDate getAccrualStartDate() {
        return period.accrual().getStartDate();
    }

    @Override
    public LocalDate getAccrualEndDate() {
        return period.accrual().getEndDate();
    }
}
