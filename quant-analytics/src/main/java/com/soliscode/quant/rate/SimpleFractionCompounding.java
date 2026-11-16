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
package com.soliscode.quant.rate;

import org.hipparchus.exception.LocalizedCoreFormats;
import org.hipparchus.exception.MathIllegalStateException;
import org.jspecify.annotations.Nullable;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.time.Frequency;

/// Compounding that is periodic over whole periods and simple over the fraction of a period left (F-006 design
/// section 3.6). With M periods a year, T = tM periods, n = &lfloor;T&rfloor; and &phi; = T &minus; n,
///
/// cf(y, t) = (1 + y/M)^n &middot; (1 + (y/M)&middot;&phi;).
///
/// Source: 31 CFR Part 356, Appendix B, Section VI.D, the Treasury bill investment rate, which this gives at M = 2
/// with t = r/y (actual days to maturity over y, [com.soliscode.quant.time.daycount.ActualOverYDayCount]):
/// - VI.D.1, "for bills of not more than one half-year to maturity", T &le; 1: cf = 1 + i&middot;r/y, so
///   "i = \[(100 &minus; P)/P &times; y/r\]";
/// - VI.D.2, "for bills of more than one half-year to maturity", 1 &lt; T &le; 2: cf = (1 + i/2)(1 + i(r &minus;
///   y/2)/y), so "P \[1 + (r &minus; y/2)(i/y)\] (1 + i/2) = 100".
///
/// At a whole number of periods the factor is (1 + y/M)^T, so it is continuous in t.
///
/// ## The implied rate
///
/// [#impliedRate(double, double, Frequency)] solves cf(y, t) = C for y. For n = 0 it is linear, y = (C &minus; 1)/t.
/// For n = 1 it is the quadratic a&middot;y&sup2; + b&middot;y + c = 0, a = &phi;/M&sup2;, b = t, c = 1 &minus; C
/// (at M = 2 Appendix B's "\[r/(2y) &minus; .25\] i&sup2; + (r/y) i + ((P &minus; 100)/P) = 0"), whose root
/// "i = (&minus;b + &radic;(b&sup2; &minus; 4ac)) / 2a" is taken in the rationalized form
/// y = 2c / (&minus;b &minus; &radic;(b&sup2; &minus; 4ac)), which holds at a = 0 too. Beyond, the factor is
/// increasing in the rate above &minus;M, so the rate is found by bisection from &minus;M to 1 (widened by doubling
/// until it brackets the factor) to an interval of at most 1e-12, within at most 200 evaluations of the factor; if it
/// has not converged by then, it throws Hipparchus's `MathIllegalStateException`, specifier `MAX_COUNT_EXCEEDED`.
///
/// Instances have no state; use [CompoundingMethod#SIMPLE_FRACTION].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class SimpleFractionCompounding implements Compounding {

    /// The width of the interval at which the bisection stops.
    static final double ACCURACY = 1e-12;

    /// The most evaluations of the factor the bisection makes.
    static final int MAX_EVALUATIONS = 200;

    /// Creates the compounding. [CompoundingMethod#SIMPLE_FRACTION] is the shared instance.
    public SimpleFractionCompounding() {
    }

    /// {@inheritDoc}
    /// The name is "Simple fraction".
    @Override
    public String name() {
        return "Simple fraction";
    }

    /// The name.
    ///
    /// @return the name
    @Override
    public String toString() {
        return name();
    }

    /// Instances have no state, so all are equal.
    ///
    /// @param obj the object to compare with
    /// @return `true` if `obj` is a `SimpleFractionCompounding`
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof SimpleFractionCompounding;
    }

    /// The hash code of the class.
    ///
    /// @return the hash code
    @Override
    public int hashCode() {
        return SimpleFractionCompounding.class.hashCode();
    }

    /// {@inheritDoc}
    /// The factor is (1 + y/M)^n &middot; (1 + (y/M)&middot;&phi;), as the class description says.
    @Override
    public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
        final double timesPerYear = frequency.getTimesPerYear();
        final double periods = years * timesPerYear;
        final double whole = Math.floor(periods);
        final double periodRate = annualRate / timesPerYear;
        return Math.pow(1.0 + periodRate, whole) * (1.0 + periodRate * (periods - whole));
    }

    /// {@inheritDoc}
    /// The factor is (1 + y/M)^n &middot; (1 + (y/M)&middot;&phi;), as the class description says.
    @Override
    public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
        final Algebra<N> alg = Algebras.of(annualRate);
        final double timesPerYear = frequency.getTimesPerYear();
        final double periods = years * timesPerYear;
        final double whole = Math.floor(periods);
        final N periodRate = alg.divide(annualRate, timesPerYear);
        return alg.multiply(alg.pow(alg.add(periodRate, 1.0), whole),
            alg.add(alg.multiply(periodRate, periods - whole), 1.0));
    }

    /// {@inheritDoc}
    /// The rate is found as the class description says.
    ///
    /// @throws IllegalArgumentException if `years` is not positive, or the factor is not positive over a whole
    ///      period or more, where no rate above &minus;M gives it
    /// @throws MathIllegalStateException if the bisection has not converged within 200 evaluations (specifier
    ///     `MAX_COUNT_EXCEEDED`)
    @Override
    public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
        if (!(years > 0.0)) {
            throw new IllegalArgumentException("years must be positive: " + years);
        }
        final double timesPerYear = frequency.getTimesPerYear();
        final double periods = years * timesPerYear;
        final double whole = Math.floor(periods);
        if (whole == 0.0) {
            return (compoundFactor - 1.0) / years;
        }
        if (!(compoundFactor > 0.0)) {
            throw new IllegalArgumentException("compoundFactor must be positive over a whole period or more: "
                + compoundFactor);
        }
        if (whole == 1.0) {
            final double a = (periods - whole) / (timesPerYear * timesPerYear);
            final double b = years;
            final double c = 1.0 - compoundFactor;
            return 2.0 * c / (-b - Math.sqrt(b * b - 4.0 * a * c));
        }
        return bisect(compoundFactor, years, frequency);
    }

    private double bisect(final double target, final double years, final Frequency frequency) {
        double low = -frequency.getTimesPerYear();
        double high = 1.0;
        int evaluations = 1;
        while (compoundFactor(high, years, frequency) < target) {
            low = high;
            high = 2.0 * high;
            evaluations++;
            checkEvaluations(evaluations);
        }
        while (high - low > ACCURACY) {
            final double mid = low + (high - low) / 2.0;
            if (mid <= low || mid >= high) {
                break;
            }
            evaluations++;
            checkEvaluations(evaluations);
            if (compoundFactor(mid, years, frequency) < target) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return low + (high - low) / 2.0;
    }

    private static void checkEvaluations(final int evaluations) {
        if (evaluations > MAX_EVALUATIONS) {
            throw new MathIllegalStateException(LocalizedCoreFormats.MAX_COUNT_EXCEEDED, MAX_EVALUATIONS);
        }
    }

    /// {@inheritDoc}
    /// The domain is 1 + r/M &gt; 0, whatever the time: the whole periods' factor needs it, and the fraction's factor
    /// 1 + (r/M)&middot;f, with f below 1, follows from it.
    @Override
    public boolean allowsRate(final double annualRate, final double years, final Frequency frequency) {
        return Double.isFinite(annualRate) && 1.0 + annualRate / frequency.getTimesPerYear() > 0.0
                && Compounding.finiteDiscount(this, annualRate, years, frequency);
    }
}
