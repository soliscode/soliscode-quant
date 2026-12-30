/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.ArrayList;
import java.util.List;

import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.model.Scenario;

/// The notional repaid at par on every coupon date, in amounts that make each coupon and its repayment add up to one
/// level payment, as an annuity's do.
///
/// With c_k what the k-th coupon pays for each unit of notional, the level payment on a notional N is
/// N / &Sigma;_k &Pi;_{j&le;k} 1/(1 + c_j). Where every c is the same, over n periods, that is the annuity formula,
/// N&middot;c / (1 &minus; (1 + c)^&minus;n); at a rate of 0 the repayments are equal. The payments are level whatever
/// the coupon's day count, over a short or long period too. Nothing is rounded to a cent.
///
/// Terms by which a coupon is more than the level payment are refused, naming `principal`, since its repayment would be
/// negative. A long period can make one, and so can a high rate over many periods of unequal length.
///
/// It is for a fixed coupon of one rate. A loan whose rate changes may keep its term or its payment, and a
/// [PrincipalTerms] of your own can say which.
public record LevelPayments() implements PrincipalTerms {

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming `principal` if the leg has no coupon, one that is not a [FixedCoupon],
    ///         or coupons of more than one rate.
    @Override
    public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
        final double[] interest = interestPerUnit(periods.coupons());
        // What is outstanding in each period for a payment of 1, from the last back: each step divides the rounding of
        // the one before it by 1 + c, where a walk forward from the notional would multiply it.
        final double[] outstanding = new double[interest.length + 1];
        for (int i = interest.length - 1; i >= 0; i--) {
            outstanding[i] = (outstanding[i + 1] + 1.0) / (1.0 + interest[i]);
        }
        final double level = periods.notional() / outstanding[0];

        final List<PrincipalPayment> payments = new ArrayList<>(interest.length);
        for (int i = 0; i < interest.length - 1; i++) {
            payments.add(Repayments.partial(periods.couponPeriods().get(i).scheduled().getEndDate(),
                    level * (outstanding[i] - outstanding[i + 1]), periods));
        }
        payments.add(Repayments.full(periods.couponPeriods().getLast().scheduled().getEndDate(), periods));
        return payments;
    }

    /// What each coupon pays for a unit of notional.
    private static double[] interestPerUnit(final List<InterestPayment> coupons) {
        if (coupons.isEmpty()) {
            throw new IllegalArgumentException("principal: level payments need a coupon");
        }
        final double[] interest = new double[coupons.size()];
        double rate = 0.0;
        for (int i = 0; i < interest.length; i++) {
            if (!(coupons.get(i) instanceof FixedCoupon coupon)) {
                throw new IllegalArgumentException("principal: level payments need fixed coupons, not "
                        + coupons.get(i));
            }
            final double own = coupon.getAccrualRate().getAnnualRate();
            if (i > 0 && own != rate) {
                throw new IllegalArgumentException("principal: level payments need one rate, not " + rate + " and "
                        + own);
            }
            rate = own;
            interest[i] = coupon.getCashAmount(Scenario.empty(), 1.0);
        }
        return interest;
    }
}
