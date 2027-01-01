/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.hipparchus.analysis.differentiation.DerivativeStructure;

import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCount;

/// Discounting period by period, as a floater's discount margin does (F-002 design section 5): from settlement to a
/// date the factor is Π(1 + x·τ) over the periods between them, with simple interest within one. It is an ordinary
/// basis of two parts: a day count that gives a date's position among the periods, 1.5 half-way through the second,
/// and a compounding that reads one.
///
/// @param settleDate the settlement date, at which the first period starts.
/// @param ends       the periods' ends, in order, all after settlement.
/// @param lengths    the periods' lengths τ.
/// @param dayCount   the day count the lengths are on.
record PeriodChain(LocalDate settleDate, List<LocalDate> ends, List<Double> lengths, DayCount dayCount)
        implements Compounding {

    private static final int MAXIMUM_STEPS = 100;
    private static final double RATE_TOLERANCE = 1e-15;

    /// Makes the basis of the periods that end on the dates given.
    static InterestRateBasis basis(final LocalDate settleDate, final List<LocalDate> ends, final DayCount dayCount) {
        final List<Double> lengths = new ArrayList<>(ends.size());
        LocalDate start = settleDate;
        for (final LocalDate end : ends) {
            lengths.add(dayCount.yearFraction(start, end));
            start = end;
        }
        final PeriodChain chain = new PeriodChain(settleDate, List.copyOf(ends), List.copyOf(lengths), dayCount);
        return new InterestRateBasis(new Position(chain), chain, Frequency.ANNUAL);
    }

    /// The position of a date: the periods from settlement to it, the last one in part. Settlement, and a date before
    /// it, is at 0, where no period is left too.
    double position(final LocalDate date) {
        LocalDate start = settleDate;
        for (int i = 0; i < ends.size(); i++) {
            final LocalDate end = ends.get(i);
            if (date.isBefore(end)) {
                final double length = lengths.get(i);
                if (!date.isAfter(start) || !(length > 0.0)) {
                    return i;
                }
                // A day count whose year depends on the end, such as Actual/365L, can give a part more than the whole.
                return i + Math.min(dayCount.yearFraction(start, date) / length, 1.0);
            }
            start = end;
        }
        if (date.isAfter(start)) {
            throw new IllegalArgumentException("date: " + date + " is after the last period, which ends on " + start);
        }
        return ends.size();
    }

    /// The part of period i before a position, as a length.
    private double lengthBefore(final int i, final double position) {
        return lengths.get(i) * Math.min(position - i, 1.0);
    }

    @Override
    public String name() {
        return "Period by period";
    }

    /// The product of the periods' factors, or NaN where one is not positive: two such periods would otherwise make a
    /// positive factor, and a solve a false root.
    @Override
    public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
        double factor = 1.0;
        for (int i = 0; i < years; i++) {
            final double period = 1.0 + annualRate * lengthBefore(i, years);
            factor *= period > 0.0 ? period : Double.NaN;
        }
        return factor;
    }

    @Override
    @SuppressWarnings("unchecked") // each case returns the type it was given
    public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
        return switch (annualRate) {
            case Double rate -> (N) Double.valueOf(compoundFactor(rate.doubleValue(), years, frequency));
            case DerivativeStructure rate -> {
                DerivativeStructure factor = rate.getField().getOne();
                for (int i = 0; i < years; i++) {
                    final DerivativeStructure period = rate.multiply(lengthBefore(i, years)).add(1.0);
                    factor = factor.multiply(period.getValue() > 0.0 ? period : period.multiply(Double.NaN));
                }
                yield (N) factor;
            }
            default -> throw new IllegalArgumentException("annualRate: a rate of type "
                    + annualRate.getClass().getName() + " is not supported");
        };
    }

    @Override
    public double discountFactorDerivative(final double annualRate, final double years, final Frequency frequency) {
        double sum = 0.0;
        for (int i = 0; i < years; i++) {
            final double length = lengthBefore(i, years);
            sum += length / (1.0 + annualRate * length);
        }
        return -sum / compoundFactor(annualRate, years, frequency);
    }

    /// The rate at which 1 grows to a factor: closed for one period, and otherwise found by Newton's method on the
    /// factor's logarithm, which rises with the rate and is concave. From below the root each step stays below it, so
    /// the steps only rise to it. Periods with no time in them, such as 30 to 31 January on 30E/360, have a factor of
    /// one at every rate, so where there are no others no rate is implied.
    @Override
    public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
        if (!(years > 0.0) || !(compoundFactor > 0.0) || Double.isInfinite(compoundFactor)) {
            throw new IllegalArgumentException("compoundFactor: " + compoundFactor + " over " + years
                    + " periods has no rate");
        }
        double longest = 0.0;
        for (int i = 0; i < years; i++) {
            longest = Math.max(longest, lengthBefore(i, years));
        }
        if (!(longest > 0.0)) {
            throw new IllegalArgumentException("settleDate: " + settleDate + " has no time after it, on "
                    + dayCount.name() + ", to the date discounted to, so every rate gives the same price");
        }
        if (years <= 1.0) {
            return (compoundFactor - 1.0) / longest;
        }
        // Below it a period's factor is not positive.
        final double lowest = -1.0 / longest;
        final double target = Math.log(compoundFactor);
        double rate = 0.0;
        for (int step = 0; step < MAXIMUM_STEPS; step++) {
            double value = -target;
            double slope = 0.0;
            for (int i = 0; i < years; i++) {
                final double length = lengthBefore(i, years);
                value += Math.log1p(rate * length);
                slope += length / (1.0 + rate * length);
            }
            final double newton = rate - value / slope;
            final double next = newton > lowest ? newton : 0.5 * (rate + lowest);
            if (Math.abs(next - rate) <= RATE_TOLERANCE * Math.max(1.0, Math.abs(next))) {
                return next;
            }
            rate = next;
        }
        throw new SolverException(SolverException.Reason.MAX_EVALUATIONS, "rate", lowest, Double.POSITIVE_INFINITY,
                MAXIMUM_STEPS, "the rate of a compound factor of " + compoundFactor);
    }

    @Override
    public boolean allowsRate(final double annualRate, final double years, final Frequency frequency) {
        for (int i = 0; i < years; i++) {
            if (!(1.0 + annualRate * lengthBefore(i, years) > 0.0)) {
                return false;
            }
        }
        return Compounding.finiteDiscount(this, annualRate, years, frequency);
    }

    /// {@inheritDoc}
    /// It is over whole cycles of a perpetual's periods, whose lengths repeat (F-002 design section 6): each multiplies
    /// the factor by the same product.
    @Override
    public boolean isGeometric() {
        return true;
    }

    /// The day count of the basis: the position of a date among the periods, from settlement.
    ///
    /// @param chain the periods.
    private record Position(PeriodChain chain) implements DayCount {

        @Override
        public String name() {
            return "Periods";
        }

        @Override
        public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
            return chain.dayCount().daysBetween(firstDate, secondDate);
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
            return chain.position(secondDate) - chain.position(firstDate);
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate,
                final LocalDate refPeriodStart, final LocalDate refPeriodEnd) {
            return yearFraction(firstDate, secondDate);
        }
    }
}
