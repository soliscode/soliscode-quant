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
package com.soliscode.quant.model.lattice;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverFailures;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.rate.PeriodicCompounding;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The calibration of [RateLattice] (F-007, #24): the Black-Derman-Toy tree calibrated by state prices.
///
/// The curves are on the 30/360 day count of ISDA 2006 section 4.16(f), compounded semiannually: a zero rate z at t
/// years gives the discount factor (1 + z/2)^(−2t). Every level date falls on a whole number of months from the
/// curve's base date, so t is exact, and on one of the curve's points, so no interpolation enters. The expected
/// discount factors are worked in each test from that formula and the rates stated, not by the lattice.
///
/// The published tree is J. Carpenter's (NYU Stern, "Fixed Income Financial Engineering", lecture notes, pp. 2–8,
/// https://pages.stern.nyu.edu/~jcarpen0/courses/b403333/15fineng.pdf): BDT with constant volatility σ = 0.17 at
/// h = 0.5, calibrated to zero rates of 5.54%, 5.45%, 5.47% and 5.50% at 0.5 to 2 years compounded semiannually,
/// with branches 1/2, its short rates printed to 0.001%. Its rates are compared to 1e-5 per unit of rate: half the
/// printed unit is 5e-6, and the notes give their drifts to four figures (F-007 design section 7).
@DisplayName("The calibration of the rate lattice")
class RateLatticeCalibrationTest {

    /// Carpenter's rates are printed to 0.001%, from drifts printed to four figures.
    private static final double PRINTED_RATE_TOLERANCE = 1e-5;
    /// The calibration solves each level to 1e-12 in its central rate, so a level reprices its target to 1e-10
    /// relative over 30 years (F-007 design section 7).
    private static final double REPRICING_TOLERANCE = 1e-10;
    /// A ratio or a rate that is a closed form of the lattice's own figures, to the rounding of a few operations.
    private static final double CLOSED_FORM_TOLERANCE = 1e-12;

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);

    private static final LocalDate ROOT = LocalDate.of(2026, 1, 15);

    /// The root and the n half-years after it.
    private static List<LocalDate> halfYears(final int n) {
        final List<LocalDate> dates = new ArrayList<>();
        for (int k = 0; k <= n; k++) {
            dates.add(ROOT.plusMonths(6L * k));
        }
        return dates;
    }

    /// A curve based on a date with a point every half-year, from 0.5 to the years given, at the rate a function
    /// of the years gives.
    private static ZeroRateCurve curve(final LocalDate base, final double years, final DoubleUnaryOperator rate) {
        final ZeroRateCurve.Builder builder = new ZeroRateCurve.Builder().setBaseDate(base).setBasis(BASIS);
        for (double t = 0.5; t <= years + 1e-9; t += 0.5) {
            builder.addPoint(t, rate.applyAsDouble(t));
        }
        return builder.build();
    }

    /// (1 + z/2)^(−2t).
    private static double discount(final double rate, final double years) {
        return Math.pow(1.0 + rate / 2.0, -2.0 * years);
    }

    private static double statePriceSum(final RateLattice lattice, final int level) {
        double sum = 0.0;
        for (int j = 0; j <= level; j++) {
            sum += lattice.getNode(level, j).getStatePrice();
        }
        return sum;
    }

    @Test
    @DisplayName("Carpenter's semiannual BDT tree: each node's rate is the printed one")
    void carpenterTree() {
        final double[] zeros = {0.0554, 0.0545, 0.0547, 0.0550};
        final RateLattice lattice = new RateLattice(halfYears(4), curve(ROOT, 2.0, t -> zeros[(int) (2 * t) - 1]),
                new ConstantFactorPath<>(0.17));
        // Carpenter's printed tree, top rate first, in percent.
        final double[][] printed = {{5.54}, {6.004, 4.721}, {6.915, 5.437, 4.275}, {7.864, 6.184, 4.862, 3.823}};
        for (int k = 0; k < printed.length; k++) {
            for (int j = 0; j <= k; j++) {
                assertEquals(printed[k][j] / 100.0, lattice.getNode(k, j).getForwardRate(), PRINTED_RATE_TOLERANCE,
                        "the rate at (" + k + ", " + j + ")");
            }
        }
        // Adjacent rates are in BDT's ratio e^(2σ√h) = e^(2 × 0.17 × √0.5) = 1.2717784886…, and each branch is 1/2.
        final double ratio = Math.exp(2.0 * 0.17 * Math.sqrt(0.5));
        for (int k = 1; k < printed.length; k++) {
            for (int j = 0; j < k; j++) {
                assertEquals(ratio, lattice.getNode(k, j).getForwardRate() / lattice.getNode(k, j + 1).getForwardRate(),
                        CLOSED_FORM_TOLERANCE);
            }
        }
        for (int k = 0; k < printed.length; k++) {
            for (int j = 0; j <= k; j++) {
                assertEquals(0.5, lattice.getNode(k, j).getBranchProbability(0));
                assertEquals(0.5, lattice.getNode(k, j).getBranchProbability(1));
            }
        }
    }

    @Test
    @DisplayName("with unequal steps, adjacent rates at level k are in the ratio e^(2σ√(t_k/k))")
    void unequalSteps() {
        // A first step of 0.25 years, then half-years: t = 0.25, 0.75, 1.25, 1.75 (F-007 design section 3).
        final List<LocalDate> dates = List.of(ROOT, ROOT.plusMonths(3), ROOT.plusMonths(9), ROOT.plusMonths(15),
                ROOT.plusMonths(21));
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(ROOT).setBasis(BASIS)
                .addPoint(0.25, 0.05).addPoint(30.0, 0.05).build();
        final RateLattice lattice = new RateLattice(dates, curve, new ConstantFactorPath<>(0.17));
        final double[] times = {0.0, 0.25, 0.75, 1.25, 1.75};
        for (int k = 1; k < dates.size() - 1; k++) {
            final double ratio = Math.exp(2.0 * 0.17 * Math.sqrt(times[k] / k));
            for (int j = 0; j < k; j++) {
                assertEquals(ratio, lattice.getNode(k, j).getForwardRate() / lattice.getNode(k, j + 1).getForwardRate(),
                        CLOSED_FORM_TOLERANCE, "level " + k);
            }
            assertEquals(discount(0.05, times[k + 1]), statePriceSum(lattice, k + 1),
                    REPRICING_TOLERANCE * discount(0.05, times[k + 1]));
        }
    }

    @Test
    @DisplayName("over 30 semiannual levels of an upward curve based before the root, each level reprices the curve")
    void repricesAnUpwardCurve() {
        // The curve is based six months before the root, its rate 2% + 0.2% per year: the target at level k is
        // P(base, root + k/2) / P(base, root), with t from the base 0.5 + k/2 (F-007 R-05).
        final LocalDate base = ROOT.minusMonths(6);
        final DoubleUnaryOperator rate = t -> 0.02 + 0.002 * t;
        final RateLattice lattice = new RateLattice(halfYears(30), curve(base, 15.5, rate),
                new ConstantFactorPath<>(0.2));
        final double atRoot = discount(rate.applyAsDouble(0.5), 0.5);
        for (int k = 1; k <= 30; k++) {
            final double t = 0.5 + 0.5 * k;
            final double expected = discount(rate.applyAsDouble(t), t) / atRoot;
            assertEquals(expected, statePriceSum(lattice, k), REPRICING_TOLERANCE * expected, "level " + k);
        }
    }

    @Test
    @DisplayName("over 30 semiannual levels of a flat −0.5% curve, each level reprices the curve")
    void repricesANegativeCurve() {
        assertRepricesFlat(-0.005, 0.2, 30);
    }

    @Test
    @DisplayName("over 61 semiannual levels at σ = 0.3 on a flat 5% curve, each level reprices the curve")
    void repricesDeepAndVolatile() {
        assertRepricesFlat(0.05, 0.3, 60);
    }

    @Test
    @DisplayName("over 61 semiannual levels at σ = 0.2 on a flat −0.5% curve, each level reprices the curve")
    void repricesDeepAndNegative() {
        // From level 43 the forward rate, −0.5%, is below the domain's lower end, −2/e^(kσ√h) (F-007 design section 3).
        assertRepricesFlat(-0.005, 0.2, 60);
    }

    private static void assertRepricesFlat(final double rate, final double volatility, final int levels) {
        final RateLattice lattice = new RateLattice(halfYears(levels), curve(ROOT, levels / 2.0, t -> rate),
                new ConstantFactorPath<>(volatility));
        for (int k = 1; k <= levels; k++) {
            final double expected = discount(rate, k / 2.0);
            assertEquals(expected, statePriceSum(lattice, k), REPRICING_TOLERANCE * expected, "level " + k);
        }
        if (rate < 0.0) {
            for (int j = 0; j < levels; j++) {
                assertTrue(lattice.getNode(levels - 1, j).getForwardRate() < 0.0, "the rates are negative");
            }
        }
    }

    @Test
    @DisplayName("over 61 semiannual levels at σ = 0.3 on a flat 5% continuous curve, each level reprices the curve")
    void repricesDeepAndVolatileContinuous() {
        // The top rates reach x × e^(kσ√h) above 2.8e4 from about level 48, where e^(−rΔ) underflows to 0: a
        // negligible node, not a rate outside the domain. The discount factor is e^(−0.05 t).
        final InterestRateBasis continuous = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.CONTINUOUS, Frequency.SEMIANNUAL);
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(ROOT).setBasis(continuous)
                .addPoint(0.5, 0.05).addPoint(30.0, 0.05).build();
        final RateLattice lattice = new RateLattice(halfYears(60), curve, new ConstantFactorPath<>(0.3));
        for (int k = 1; k <= 60; k++) {
            final double expected = Math.exp(-0.05 * k / 2.0);
            assertEquals(expected, statePriceSum(lattice, k), REPRICING_TOLERANCE * expected, "level " + k);
        }
    }

    @Test
    @DisplayName("at zero volatility every node's rate is the curve's forward rate over its step")
    void zeroVolatility() {
        // The forward rate over a half-year from t to t + 0.5, semiannually compounded: 2 (P(t) / P(t + 0.5) − 1).
        final DoubleUnaryOperator rate = t -> 0.02 + 0.002 * t;
        final RateLattice lattice = new RateLattice(halfYears(10), curve(ROOT, 5.0, rate),
                new ConstantFactorPath<>(0.0));
        for (int k = 0; k < 10; k++) {
            final double from = k == 0 ? 1.0 : discount(rate.applyAsDouble(k / 2.0), k / 2.0);
            final double to = discount(rate.applyAsDouble((k + 1) / 2.0), (k + 1) / 2.0);
            final double forward = 2.0 * (from / to - 1.0);
            for (int j = 0; j <= k; j++) {
                assertEquals(forward, lattice.getNode(k, j).getForwardRate(), CLOSED_FORM_TOLERANCE, "level " + k);
            }
        }
    }

    @Test
    @DisplayName("a level whose target is not finite throws LatticeCalibrationException naming the level")
    void calibrationFailure() {
        // A zero of −300% at 0.75 years: (1 − 1.5)^(−1.5) is NaN, so level 1, from 0.5 to 0.75 years, has no target.
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(ROOT).setBasis(BASIS)
                .addPoint(0.5, 0.05).addPoint(0.75, -3.0).build();
        final List<LocalDate> dates = List.of(ROOT, ROOT.plusMonths(6), ROOT.plusMonths(9));
        final LatticeCalibrationException e = assertThrows(LatticeCalibrationException.class,
                () -> new RateLattice(dates, curve, new ConstantFactorPath<>(0.1)));
        assertEquals(1, e.getLevel());
        assertTrue(e.getMessage().contains("level 1 (" + ROOT.plusMonths(6) + ")"), e.getMessage());
        assertTrue(e.getMessage().contains(ROOT.plusMonths(9).toString()), e.getMessage());
    }

    /// A caller's compounding, periodic but NaN in its `DerivativeStructure` form, which the solver's Newton steps
    /// evaluate: the bracket is found on the `double` form, then the solver meets the NaN and throws, and the
    /// calibration keeps its exception as the cause (F-001 requirements R-28a; F-007 R-08).
    @Test
    @DisplayName("a level the solver cannot solve keeps the SolverException as the cause")
    void solverFailureIsTheCause() {
        final Compounding nanDerivatives = new PeriodicCompounding() {
            @Override
            public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
                final Algebra<N> alg = Algebras.of(annualRate);
                return alg.multiply(super.compoundFactor(annualRate, years, frequency), Double.NaN);
            }
        };
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, nanDerivatives,
                Frequency.SEMIANNUAL);
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(ROOT).setBasis(basis)
                .addPoint(0.5, 0.05).addPoint(1.0, 0.05).build();
        final LatticeCalibrationException e = assertThrows(LatticeCalibrationException.class,
                () -> new RateLattice(halfYears(2), curve, new ConstantFactorPath<>(0.1)));
        assertTrue(e.getCause() instanceof SolverException, () -> String.valueOf(e.getCause()));
        SolverFailures.notFinite(e.getCause());
        assertEquals("lattice level", ((SolverException) e.getCause()).getVariable());
    }

    @Test
    @DisplayName("a volatility that is NaN or negative, and dates out of order, are refused as arguments")
    void invalidArguments() {
        final ZeroRateCurve curve = curve(ROOT, 2.0, t -> 0.05);
        final IllegalArgumentException nan = assertThrows(IllegalArgumentException.class,
                () -> new RateLattice(halfYears(4), curve, new ConstantFactorPath<>(Double.NaN)));
        assertTrue(nan.getMessage().startsWith("volatilityPath"), nan.getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> new RateLattice(halfYears(4), curve, new ConstantFactorPath<>(-0.1)));
        final IllegalArgumentException order = assertThrows(IllegalArgumentException.class,
                () -> new RateLattice(List.of(ROOT, ROOT.plusMonths(12), ROOT.plusMonths(6)), curve,
                        new ConstantFactorPath<>(0.1)));
        assertTrue(order.getMessage().startsWith("levelDates"), order.getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> new RateLattice(List.of(ROOT, ROOT), curve, new ConstantFactorPath<>(0.1)));
    }

    @Test
    @DisplayName("a lattice of n levels has n(n + 1)/2 nodes")
    void nodeCount() {
        final ZeroRateCurve curve = curve(ROOT, 15.0, t -> 0.05);
        assertEquals(1, new RateLattice(halfYears(0), curve, new ConstantFactorPath<>(0.1)).getNumberOfNodes());
        assertEquals(10, new RateLattice(halfYears(3), curve, new ConstantFactorPath<>(0.1)).getNumberOfNodes());
        assertEquals(465, new RateLattice(halfYears(29), curve, new ConstantFactorPath<>(0.1)).getNumberOfNodes());
    }

    @Test
    @DisplayName("a lattice keeps its own copy of its dates, which cannot be changed")
    void datesAreCopied() {
        final List<LocalDate> dates = new ArrayList<>(halfYears(2));
        final RateLattice lattice = new RateLattice(dates, curve(ROOT, 1.0, t -> 0.05), new ConstantFactorPath<>(0.1));
        dates.set(0, ROOT.minusYears(1));
        dates.add(ROOT.plusYears(5));
        assertEquals(halfYears(2), lattice.getLevelDates());
        assertThrows(UnsupportedOperationException.class, () -> lattice.getLevelDates().add(ROOT.plusYears(9)));
    }

    @Test
    @DisplayName("a node of the last level has no branches")
    void lastLevelHasNoBranches() {
        final RateLattice lattice = new RateLattice(halfYears(1), curve(ROOT, 0.5, t -> 0.05),
                new ConstantFactorPath<>(0.1));
        assertThrows(IndexOutOfBoundsException.class, () -> lattice.getNode(1, 0).getBranchProbability(0));
        assertEquals(1.0, lattice.getNode(1, 0).getDiscount());
    }
}
