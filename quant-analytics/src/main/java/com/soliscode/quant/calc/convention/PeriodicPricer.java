/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.calc.convention;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.NoBracketingException;
import org.apache.commons.math3.exception.TooManyEvaluationsException;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.math.solver.NewtonRaphsonWithBisectionSolver;
import com.soliscode.quant.math.solver.SolverConfig;

/// The price and yield formulas the periodic conventions share (F-006 design section 4).
///
/// Every payment after settlement S is discounted by (1 + Y/M) raised to minus its distance from S in coupon
/// periods: (E − A)/E for the period that holds S, plus one for each grid period after it, plus Σ DC_i/NL_i for an
/// odd final period. The conventions differ in four switches, which [Rules] holds:
/// - how days are counted ([DayBasis]);
/// - whether an odd first coupon is prorated (SSCM, Appendix B) or paid in full (G-33);
/// - whether accrued interest in the price is the period fraction of the coupon (SSCM, Appendix B) or
///   100·(A/B)·R with A from the regular grid (G-33(b));
/// - whether the fraction of the current period is discounted with compound interest (SSCM, G-33) or simple
///   interest, P[1 + (r/s)(i/2)] (31 CFR 356, Appendix B, Section II).
///
/// When the redemption falls in the period that holds settlement, SSCM and G-33 discount with simple interest over
/// what is left of the period: G-33(b)(i)(B)(1), Microsoft's `PRICE` for N ≤ 1, and `ODDLYIELD` for an odd last
/// period.
final class PeriodicPricer {

    /// The solver settings for a yield (F-006 R-08): accuracy 1e-10, at most 200 evaluations.
    static final SolverConfig CONVENTION_SOLVER_CONFIG = new SolverConfig(1e-10, 200);

    private static final double FIRST_LOWER = -0.5;
    private static final double FIRST_UPPER = 1.0;
    private static final int MAX_WIDENINGS = 30;
    private static final double INITIAL_GUESS = 0.05;

    private final Rules rules;

    /// A pricer with the given rules.
    ///
    /// @param rulesArg the rules
    PeriodicPricer(final Rules rulesArg) {
        this.rules = Objects.requireNonNull(rulesArg, "rules");
    }

    /// The clean price per 100 of par.
    ///
    /// @param algebra    the numeric type's algebra
    /// @param terms      the bond's terms
    /// @param settle     the settlement date
    /// @param redemption the redemption priced to
    /// @param yield      the yield, a decimal
    /// @param <N>        the numeric type
    /// @return the clean price
    <N> N price(final Algebra<N> algebra, final CouponTerms terms, final LocalDate settle,
            final Redemption redemption, final N yield) {
        final Layout layout = layout(terms, settle, redemption);
        final int m = periodsPerYear(terms);
        final N onePlus = algebra.add(algebra.divide(yield, m), 1.0);
        N value;
        if (rules.simpleFraction()) {
            value = algebra.zero(yield);
            for (final Payment payment : layout.payments()) {
                value = algebra.add(value,
                        algebra.multiply(algebra.pow(onePlus, -(payment.periods() - layout.fraction())),
                                payment.amount()));
            }
            value = algebra.divide(value, algebra.add(algebra.multiply(yield, layout.fraction() / m), 1.0));
        } else if (layout.inFinalPeriod()) {
            value = algebra.divide(layout.finalAmount(),
                    algebra.add(algebra.multiply(yield, layout.remaining() / m), 1.0));
        } else {
            value = algebra.zero(yield);
            for (final Payment payment : layout.payments()) {
                value = algebra.add(value, algebra.multiply(algebra.pow(onePlus, -payment.periods()),
                        payment.amount()));
            }
        }
        return algebra.subtract(value, layout.accruedInPrice());
    }

    /// The accrued interest paid at settlement per 100 of par.
    ///
    /// @param terms  the bond's terms
    /// @param settle the settlement date
    /// @return the accrued interest
    double accruedInterest(final CouponTerms terms, final LocalDate settle) {
        if (terms.isZeroCoupon()) {
            return 0.0;
        }
        checkSettle(terms, settle);
        if (!settle.isBefore(terms.maturityDate())) {
            throw new IllegalArgumentException("settle " + settle + " must be before maturity " + terms.maturityDate());
        }
        final CouponGrid grid = CouponGrid.of(terms);
        final LocalDate start = accrualStart(terms, grid, settle);
        if (rules.msrb()) {
            // G-33(a): Rate x Par x days / 360, the days from the previous interest payment date (the dated date
            // for a first coupon), counted by G-33(e).
            return 100.0 * terms.annualRate() * rules.basis().days(start, settle, grid.isEndOfMonth()) / 360.0;
        }
        return terms.regularCoupon() * grid.periods(start, settle, rules.basis(), terms.paymentsPerYear());
    }

    /// The yield, a decimal, that gives a clean price.
    ///
    /// @param terms      the bond's terms
    /// @param settle     the settlement date
    /// @param redemption the redemption priced to
    /// @param price      the clean price per 100 of par
    /// @return the yield
    /// @throws YieldNotFoundException if no yield above −M gives the price, or the solver does not converge
    double yieldFromPrice(final CouponTerms terms, final LocalDate settle, final Redemption redemption,
            final double price) {
        if (!(price > 0.0) || !Double.isFinite(price)) {
            throw new IllegalArgumentException("price must be positive and finite: " + price);
        }
        final Layout layout = layout(terms, settle, redemption);
        final int m = periodsPerYear(terms);
        if (layout.inFinalPeriod() && !rules.simpleFraction()) {
            // G-33(b)(ii)(B)(1) and ODDLYIELD: the yield in closed form.
            final double full = price + layout.accruedInPrice();
            final double yield = (layout.finalAmount() / full - 1.0) * m / layout.remaining();
            if (!(yield > -m) || !Double.isFinite(yield)) {
                throw new YieldNotFoundException("no yield above " + -m + " gives the price " + price + " to "
                        + redemption.date());
            }
            return yield;
        }
        return solve(terms, settle, redemption, price);
    }

    private double solve(final CouponTerms terms, final LocalDate settle, final Redemption redemption,
            final double target) {
        final int m = periodsPerYear(terms);
        final UnivariateDifferentiableFunction difference = new UnivariateDifferentiableFunction() {
            @Override
            public double value(final double y) {
                return price(Algebras.DOUBLE, terms, settle, redemption, y) - target;
            }

            @Override
            public DerivativeStructure value(final DerivativeStructure y) {
                return price(Algebras.DERIVATIVE_STRUCTURE, terms, settle, redemption, y).subtract(target);
            }
        };
        double lower = FIRST_LOWER;
        double upper = FIRST_UPPER;
        for (int i = 0; i < MAX_WIDENINGS && difference.value(upper) > 0.0; i++) {
            upper *= 2.0;
        }
        for (int i = 0; i < MAX_WIDENINGS && difference.value(lower) < 0.0; i++) {
            lower = (lower - m) / 2.0;
        }
        if (difference.value(upper) > 0.0 || difference.value(lower) < 0.0) {
            throw new YieldNotFoundException("no yield above " + -m + " gives the price " + target + " to "
                    + redemption.date());
        }
        final NewtonRaphsonWithBisectionSolver solver =
                new NewtonRaphsonWithBisectionSolver(CONVENTION_SOLVER_CONFIG.getAccuracy());
        try {
            return solver.solve(CONVENTION_SOLVER_CONFIG.getMaxEvals(), difference, lower, upper, INITIAL_GUESS);
        } catch (final TooManyEvaluationsException | NoBracketingException e) {
            throw new YieldNotFoundException("the yield for the price " + target + " to " + redemption.date()
                    + " did not converge", e);
        }
    }

    private Layout layout(final CouponTerms terms, final LocalDate settle, final Redemption redemption) {
        checkSettle(terms, settle);
        final LocalDate end = redemption.date();
        if (!settle.isBefore(end)) {
            throw new IllegalArgumentException("settle " + settle + " must be before the redemption date " + end);
        }
        if (end.isAfter(terms.maturityDate())) {
            throw new IllegalArgumentException("the redemption date " + end + " is after maturity "
                    + terms.maturityDate());
        }
        final boolean zero = terms.isZeroCoupon();
        final CouponGrid grid = zero ? new CouponGrid(end, 6, false) : CouponGrid.of(terms);
        final DayBasis basis = rules.basis();
        final boolean eom = grid.isEndOfMonth();
        final int m = periodsPerYear(terms);
        final double coupon = terms.regularCoupon();
        final LocalDate lastRegular = zero ? end : terms.lastRegularDate();
        final boolean endOnGrid = !end.isAfter(lastRegular) && grid.isOnGrid(end);
        final int endIndex = grid.indexOnOrBefore(end);
        final LocalDate finalStart = end.isAfter(lastRegular) ? lastRegular
                : endOnGrid ? grid.date(endIndex - 1) : grid.date(endIndex);

        // The settlement's period and the fraction of it left: (E - A)/E.
        final int settleIndex = grid.indexOnOrBefore(settle);
        final LocalDate periodStart = grid.date(settleIndex);
        final double length = basis.periodLength(periodStart, grid.date(settleIndex + 1), eom, m);
        final double fraction = (length - basis.days(periodStart, settle, eom)) / length;

        // The coupons before the redemption date, and the final payment.
        final List<Payment> payments = new ArrayList<>();
        if (!zero) {
            for (int k = settleIndex + 1; grid.date(k).isBefore(end) && !grid.date(k).isAfter(lastRegular); k++) {
                final LocalDate date = grid.date(k);
                if (!date.isBefore(terms.firstRegularDate())) {
                    payments.add(new Payment(couponOn(terms, grid, date), fraction + (k - settleIndex - 1)));
                }
            }
        }
        // The coupon paid with the redemption: a full one on a grid date, except a prorated odd first coupon; for
        // an odd final period, the fraction of the coupon it spans (R-02, R-07, R-22).
        final double finalCoupon;
        if (zero) {
            finalCoupon = 0.0;
        } else if (endOnGrid && !prorates(terms, grid)) {
            finalCoupon = coupon;
        } else {
            finalCoupon = coupon * grid.periods(previousPaymentOrDated(terms, grid, end), end, basis, m);
        }
        final double finalAmount = redemption.price() + finalCoupon;
        final double finalPeriods = endOnGrid
                ? fraction + (endIndex - settleIndex - 1)
                : fraction + (grid.indexOnOrBefore(finalStart) - settleIndex - 1)
                        + grid.periods(finalStart, end, basis, m);
        payments.add(new Payment(finalAmount, finalPeriods));

        final boolean inFinalPeriod = !settle.isBefore(finalStart);
        final boolean inOddLast = inFinalPeriod && !endOnGrid;
        final double remaining = endOnGrid || !inFinalPeriod ? fraction : grid.periods(settle, end, basis, m);
        final double accrued;
        if (zero) {
            accrued = 0.0;
        } else if (rules.msrb() && !inOddLast
                && !(isLongFirst(terms, grid) && settle.isBefore(terms.firstRegularDate()))) {
            // G-33(b): 100 x (A/B) x R, A counted from the regular grid's previous date.
            accrued = 100.0 * terms.annualRate() * basis.days(periodStart, settle, eom) / 360.0;
        } else {
            accrued = coupon * grid.periods(accrualStart(terms, grid, settle), settle, basis, m);
        }
        return new Layout(payments, finalAmount, fraction, remaining, inFinalPeriod, accrued);
    }

    private double couponOn(final CouponTerms terms, final CouponGrid grid, final LocalDate date) {
        if (prorates(terms, grid) && date.equals(terms.firstRegularDate())) {
            return terms.regularCoupon() * grid.periods(terms.datedDate(), date, rules.basis(),
                    terms.paymentsPerYear());
        }
        return terms.regularCoupon();
    }

    /// Whether an odd first coupon is prorated: always for SSCM and Appendix B; for G-33 only a long one, for which
    /// G-33 has no rule (its interpretation of 25 August 1986, note 2, excludes long first coupons), so it is
    /// priced as SSCM prices one (F-006 R-22).
    private boolean prorates(final CouponTerms terms, final CouponGrid grid) {
        return rules.prorateOddFirst() || (rules.msrb() && isLongFirst(terms, grid));
    }

    /// Whether the first coupon period spans more than one regular period.
    private static boolean isLongFirst(final CouponTerms terms, final CouponGrid grid) {
        return !terms.isZeroCoupon()
                && terms.datedDate().isBefore(grid.date(grid.indexOnOrBefore(terms.firstRegularDate()) - 1));
    }

    /// The date interest accrues from at `date`: the last coupon date on or before it, or the dated date.
    private static LocalDate accrualStart(final CouponTerms terms, final CouponGrid grid, final LocalDate date) {
        if (date.isBefore(terms.firstRegularDate())) {
            return terms.datedDate();
        }
        final LocalDate last = date.isAfter(terms.lastRegularDate()) ? terms.lastRegularDate()
                : grid.date(grid.indexOnOrBefore(date));
        return last.isBefore(terms.datedDate()) ? terms.datedDate() : last;
    }

    /// The coupon date before `end`, or the dated date if there is none.
    private static LocalDate previousPaymentOrDated(final CouponTerms terms, final CouponGrid grid,
            final LocalDate end) {
        if (!end.isAfter(terms.firstRegularDate())) {
            return terms.datedDate();
        }
        return accrualStart(terms, grid, end.minusDays(1));
    }

    /// M: the coupons a year, or 2 for a zero, which is priced on a semiannual grid (F-006 R-15, R-21).
    private static int periodsPerYear(final CouponTerms terms) {
        return terms.isZeroCoupon() ? 2 : terms.paymentsPerYear();
    }

    private static void checkSettle(final CouponTerms terms, final LocalDate settle) {
        Objects.requireNonNull(settle, "settle");
        if (settle.isBefore(terms.datedDate())) {
            throw new IllegalArgumentException("settle " + settle + " is before the dated date "
                    + terms.datedDate());
        }
    }

    /// The four switches between the conventions.
    ///
    /// @param basis           how days are counted
    /// @param prorateOddFirst whether an odd first coupon is prorated (SSCM, Appendix B)
    /// @param msrb            whether accrued interest follows G-33 (a) and (b)
    /// @param simpleFraction  whether the current period's fraction is discounted with simple interest (Appendix B)
    record Rules(DayBasis basis, boolean prorateOddFirst, boolean msrb, boolean simpleFraction) {
    }

    /// A payment: its amount per 100 and its distance from settlement in coupon periods.
    private record Payment(double amount, double periods) {
    }

    /// What a price needs of the bond at a settlement date.
    private record Layout(List<Payment> payments, double finalAmount, double fraction, double remaining,
            boolean inFinalPeriod, double accruedInPrice) {
    }
}
