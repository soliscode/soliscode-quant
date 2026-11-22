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

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.math.DifferentiableFunction;
import com.soliscode.quant.math.RootSolvers;
import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;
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
/// increasing in the rate above &minus;M, so the rate is found between &minus;M and 1, the upper end widened by
/// doubling until it brackets the factor, by [SolverMethod#NEWTON_BISECTION] with the closed-form derivative,
/// to an accuracy of 1e-12 on the rate (or the spacing of doubles there, where that is wider) and 1e-12 relative on
/// the factor (or a few times the factor's change over a rounding of 1 + y/M, where that is wider, near
/// y = &minus;M), within at most 200 evaluations of the factor in all, the search's included (F-001 requirements
/// R-28a). Where the factor overflows a double between the bracket's ends it solves on the factor's logarithm, so that
/// does not stop it. If it has not converged by then, it throws a [SolverException].
///
/// Instances have no state; use [CompoundingMethod#SIMPLE_FRACTION].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class SimpleFractionCompounding implements Compounding {

    /// The solve's accuracy on the rate, and on the factor relative to the larger of the factor and 1.
    static final double ACCURACY = 1e-12;

    /// The most evaluations of the factor the solve makes, the bracket's search included.
    static final int MAX_EVALUATIONS = 200;

    /// The difference of the factor's and the target's logarithms within which the solve takes the factor's relative
    /// residual in place of it ({@value}): there the factor is within about 0.1% of the target, so finite, and the
    /// relative residual is accurate in its sign.
    static final double NEAR = 1e-3;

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
    /// @throws SolverException if the solve has not converged within 200 evaluations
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
        return solve(compoundFactor, years, frequency);
    }

    private double solve(final double target, final double years, final Frequency frequency) {
        double low = -frequency.getTimesPerYear();
        double high = 1.0;
        int evaluations = 1;
        while (residual(high, target, years, frequency) < 0.0) {
            if (evaluations >= MAX_EVALUATIONS) {
                throw new SolverException(SolverException.Reason.MAX_EVALUATIONS, "implied rate", low, high,
                        evaluations, "no rate up to " + high + " gives the factor " + target);
            }
            low = high;
            high = 2.0 * high;
            evaluations++;
        }
        // The search's evaluations come out of the solve's budget, which evaluates the two ends again. Above a rate
        // of about 8,192 the doubles are further apart than ACCURACY, so the rate is located to their spacing. The
        // residual is relative to the factor.
        final SolverConfig config = new SolverConfig(SolverMethod.NEWTON_BISECTION,
                Math.max(ACCURACY, Math.ulp(high)), residualAccuracy(target, years, frequency),
                MAX_EVALUATIONS - evaluations, low, high);
        final DifferentiableFunction function = new DifferentiableFunction() {
            @Override
            public double value(final double rate) {
                return residual(rate, target, years, frequency);
            }

            @Override
            public double valueAndDerivative(final double rate, final double[] derivative) {
                derivative[0] = residualDerivative(rate, target, years, frequency);
                return residual(rate, target, years, frequency);
            }
        };
        try {
            return RootSolvers.solve("implied rate", function, config, SolverMethod.NEWTON_BISECTION,
                    low + (high - low) / 2.0);
        } catch (final SolverException e) {
            // The failure counts the bracket's search too.
            throw new SolverException(e.getReason(), e.getVariable(), e.getLower(), e.getUpper(),
                    evaluations + e.getEvaluations(), "the bracket's search took " + evaluations + " and the solve "
                    + e.getEvaluations() + " evaluations of the factor, for the factor " + target + ": "
                    + e.getMessage());
        }
    }

    /// The accuracy on the factor's relative residual: [#ACCURACY], or, where the doubles near the root cannot meet
    /// it, a few times the factor's relative change over the rounding of 1 + y/M. That change is about
    /// n&middot;&epsilon;&middot;max(1, |y/M|)/(1 + y/M); near y = &minus;M it far exceeds 1e-12 (a factor of 1e-12
    /// over two years annually misses by some 6e-11 at the nearest double), and elsewhere it is below it. The root's
    /// 1 + y/M is estimated as C^(1/n), n the whole periods; where that underflows to 0, next to y = &minus;M,
    /// there is no residual test, and the location test alone stops the solve.
    private static double residualAccuracy(final double target, final double years, final Frequency frequency) {
        final double whole = Math.floor(years * frequency.getTimesPerYear());
        // For C < 1 the fraction's factor 1 + (y/M)phi is at most 1, so this underestimates 1 + y/M, and the bound
        // is conservative; for C > 1 the ratio below barely depends on the estimate.
        final double onePlusRate = Math.pow(target, 1.0 / whole);
        final double rounding = 4.0 * whole * Math.ulp(1.0) * Math.max(1.0, Math.abs(onePlusRate - 1.0)) / onePlusRate;
        // Where no bound is finite, next to y = -M, there is no residual test: the location test governs.
        return Double.isFinite(rounding) ? Math.max(ACCURACY, rounding) : Double.POSITIVE_INFINITY;
    }

    /// The residual of the factor at a rate. Far from the target, where the logarithms differ by more than
    /// [#NEAR], it is their difference, which stays finite where the factor overflows a double, and which Newton
    /// steps across in few evaluations. Near it, where two rounded logarithms can be equal though the rates differ,
    /// it is the factor's relative residual (cf &minus; C)/C, the factor being then close to C and finite. Each is
    /// accurate in its sign where it is used, and each is the factor's relative residual to first order near the root.
    private static double residual(final double annualRate, final double target, final double years,
            final Frequency frequency) {
        final double logDifference = logFactor(annualRate, years, frequency) - Math.log(target);
        final double factor = Math.abs(logDifference) <= NEAR
                ? CompoundingMethod.SIMPLE_FRACTION.compoundFactor(annualRate, years, frequency) : Double.NaN;
        // A target within 0.1% of Double.MAX_VALUE can leave the factor near it infinite: the logarithms then.
        // At y = -M the logarithm is -infinity: the most negative double keeps its sign and is finite.
        return Double.isFinite(factor) ? (factor - target) / target : Math.max(logDifference, -Double.MAX_VALUE);
    }

    /// The residual's derivative in the rate, on the same side of [#NEAR] as [#residual]: cf&prime;/cf for the
    /// logarithms' difference, and cf&prime;/C = (cf&prime;/cf)(cf/C) for the relative residual.
    private static double residualDerivative(final double annualRate, final double target, final double years,
            final Frequency frequency) {
        final double logDifference = logFactor(annualRate, years, frequency) - Math.log(target);
        final double logDerivative = logFactorDerivative(annualRate, years, frequency);
        final double factor = Math.abs(logDifference) <= NEAR
                ? CompoundingMethod.SIMPLE_FRACTION.compoundFactor(annualRate, years, frequency) : Double.NaN;
        return Double.isFinite(factor) ? logDerivative * factor / target : logDerivative;
    }

    /// The factor's logarithm, n&middot;ln(1 + y/M) + ln(1 + (y/M)&middot;&phi;), for 1 + y/M &ge; 0: finite where the
    /// factor itself would overflow a double, and &minus;&infin; at y = &minus;M with a whole period or more.
    private static double logFactor(final double annualRate, final double years, final Frequency frequency) {
        final double timesPerYear = frequency.getTimesPerYear();
        final double periods = years * timesPerYear;
        final double whole = Math.floor(periods);
        final double periodRate = annualRate / timesPerYear;
        final double wholeLog = whole == 0.0 ? 0.0 : whole * Math.log1p(periodRate);
        return wholeLog + Math.log1p(periodRate * (periods - whole));
    }

    /// The factor's logarithmic derivative in the rate, cf&prime;/cf = (1/M)&middot;\[n/(1 + y/M) +
    /// &phi;/(1 + (y/M)&middot;&phi;)\], by the product rule; it needs neither the factor nor its square, so it does
    /// not overflow where they would.
    private static double logFactorDerivative(final double annualRate, final double years,
            final Frequency frequency) {
        final double timesPerYear = frequency.getTimesPerYear();
        final double periods = years * timesPerYear;
        final double whole = Math.floor(periods);
        final double fraction = periods - whole;
        final double periodRate = annualRate / timesPerYear;
        final double wholePart = whole == 0.0 ? 0.0 : whole / (1.0 + periodRate);
        return (wholePart + fraction / (1.0 + periodRate * fraction)) / timesPerYear;
    }

    /// {@inheritDoc}
    /// The discount factor is D = 1/cf, so its derivative is &minus;D&middot;cf&prime;/cf, cf&prime;/cf the factor's
    /// logarithmic derivative (1/M)&middot;\[n/(1 + y/M) + &phi;/(1 + (y/M)&middot;&phi;)\], which does not square
    /// the factor and so does not overflow where D and its derivative are representable.
    @Override
    public double discountFactorDerivative(final double annualRate, final double years, final Frequency frequency) {
        return -discountFactor(annualRate, years, frequency) * logFactorDerivative(annualRate, years, frequency);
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
