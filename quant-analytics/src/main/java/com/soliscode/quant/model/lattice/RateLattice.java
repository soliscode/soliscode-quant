/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.lattice;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.ToDoubleBiFunction;

import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.jspecify.annotations.Nullable;

import com.soliscode.quant.math.DerivativeStructureFunction;
import com.soliscode.quant.math.DifferentiableFunction;
import com.soliscode.quant.math.RootSolvers;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * A binomial lattice of short rates calibrated to a zero rate curve: the Black-Derman-Toy (BDT) model, F. Black,
 * E. Derman and W. Toy, "A One-Factor Model of Interest Rates and Its Application to Treasury Bond Options",
 * <i>Financial Analysts Journal</i> 46(1), 1990. The lattice is constructed by providing dates for each level of the
 * tree, in strictly increasing order; the first is the root, the date the lattice values to. Normally these dates
 * are equal time steps, but the lattice handles any increasing dates (F-007 design section 3).
 * <p>
 * At each level the rates are lognormal and evenly spaced about the level's central rate x: the rate at position j
 * of level k is x·e<sup>(k &minus; 2j)σ√h</sup>, with σ the volatility at the level's date and h = t<sub>k</sub>/k
 * the mean step to the level. For equal steps of Δt, adjacent rates are in BDT's ratio e<sup>2σ√Δt</sup>. Each level
 * is calibrated by forward induction with state (Arrow-Debreu) prices (J. Hull, <i>Options, Futures, and Other
 * Derivatives</i>, the chapters on interest-rate trees; F. Jamshidian, "Forward Induction and Construction of Yield
 * Curve Diffusion Models", <i>Journal of Fixed Income</i> 1(1), 1991), so that the level's state prices times their
 * one-step discount factors sum to the curve's discount factor from the root to the next level's date. A level's
 * rates may be negative, all of them then being of the same sign, the mirror image of a lognormal level. The
 * branches have probability 1/2, as in BDT, unless a subclass gives others.
 * <p>
 * The lattice is immutable once constructed.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class RateLattice extends AbstractLattice<Double, RateLatticeNode> {

    /**
     * The calibration's solver settings: {@link SolverMethod#NEWTON_BISECTION}, an absolute accuracy of 1e-12 in a
     * level's central rate and of 1e-12 on its discount factor, and at most 100 evaluations (F-007 design section 3;
     * F-001 design section 12.4). Its bounds are not used: each level solves within the bracket it finds.
     */
    public static final SolverConfig CALIBRATION_SOLVER_CONFIG = new SolverConfig(SolverMethod.NEWTON_BISECTION,
            1e-12, 1e-12, 100, -Double.MAX_VALUE, Double.MAX_VALUE);

    /** The most times the bracket's search doubles its width, or moves an end back into the domain, on each side. */
    private static final int MAX_BRACKET_STEPS = 60;

    /** The bracket's least half-width. */
    private static final double MIN_BRACKET_WIDTH = 0.01;

    private final ZeroRateCurve rateCurve;
    private final FactorPath<Double> volatilityPath;
    private final ToDoubleBiFunction<Integer, Integer> firstBranchProbability;

    /**
     * Constructs a binomial lattice from a sequential set of dates and a rate curve, with branch probabilities of
     * 1/2.
     *
     * @param levelDates the dates that go with each level of the lattice, strictly increasing.
     * @param rateCurveArg the rate curve used to build the lattice.
     * @param volatilityPathArg the volatilities used to build the lattice.
     * @throws IllegalArgumentException if the dates are not strictly increasing, or a volatility at a level's date is
     *         negative or not finite.
     * @throws LatticeCalibrationException if a level cannot be calibrated to the curve.
     */
    public RateLattice(final List<LocalDate> levelDates, final ZeroRateCurve rateCurveArg,
            final FactorPath<Double> volatilityPathArg) {
        this(levelDates, rateCurveArg, volatilityPathArg, RateLattice::evenBranches);
    }

    /**
     * Constructs a binomial lattice from a sequential set of dates, a rate curve and the branch probabilities. The
     * function gives the probability of the branch to the first child of the node at a level and position; the
     * second branch's is 1 minus it. The calibration and the nodes both use it.
     *
     * @param levelDates the dates that go with each level of the lattice, strictly increasing.
     * @param rateCurveArg the rate curve used to build the lattice.
     * @param volatilityPathArg the volatilities used to build the lattice.
     * @param firstBranchProbabilityArg the probability of the first branch at (level, position).
     * @throws IllegalArgumentException if the dates are not strictly increasing, a volatility at a level's date is
     *         negative or not finite, or a probability is not in [0, 1].
     * @throws LatticeCalibrationException if a level cannot be calibrated to the curve.
     */
    protected RateLattice(final List<LocalDate> levelDates, final ZeroRateCurve rateCurveArg,
            final FactorPath<Double> volatilityPathArg,
            final ToDoubleBiFunction<Integer, Integer> firstBranchProbabilityArg) {
        super(levelDates, rateCurveArg.getBasis().getDayCount());
        this.rateCurve = rateCurveArg;
        this.volatilityPath = Objects.requireNonNull(volatilityPathArg, "volatilityPath");
        this.firstBranchProbability = Objects.requireNonNull(firstBranchProbabilityArg, "firstBranchProbability");
        buildLattice();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected RateLatticeNode createNode(final LocalDate date, final double timeInYears, final int level,
            final int position, final @Nullable RateLatticeNode firstChild, final @Nullable RateLatticeNode secondChild,
            final int id) {
        return new RateLatticeNode(id, date, timeInYears, firstChild, secondChild);
    }

    /**
     * {@inheritDoc}
     * For a rate lattice, this method calibrates the rates at each node in the lattice, and sets the weights, the
     * state prices and the branch probabilities of each node.
     *
     * @param levels the triangular array of lattice nodes.
     * @throws IllegalArgumentException if the lattice node array is empty, a volatility is negative or not finite, or a
     *         probability is not in [0, 1].
     * @throws LatticeCalibrationException if a level cannot be calibrated to the curve.
     */
    @Override
    protected void initNodes(final RateLatticeNode[][] levels) {
        super.initNodes(levels);
        if (levels.length == 0) {
            throw new IllegalArgumentException("Cannot initialize an empty lattice.");
        }
        final double[] volatilities = volatilities(levels.length);
        setBranchProbabilities(levels);
        calibrate(levels, volatilities);
    }

    /** BDT's branch probability, 1/2 at every node. */
    private static double evenBranches(final Integer level, final Integer position) {
        return 0.5;
    }

    /** The volatility at each level's date, each refused if negative or not finite (F-007 R-08a). */
    private double[] volatilities(final int count) {
        final double[] volatilities = new double[count];
        for (int k = 0; k < count; k++) {
            final LocalDate date = getLevelDate(k);
            final double volatility = volatilityPath.getAtDate(date);
            if (!(volatility >= 0.0) || Double.isInfinite(volatility)) {
                throw new IllegalArgumentException("volatilityPath: the volatility at " + date + " is " + volatility
                        + "; it must be finite and not negative");
            }
            volatilities[k] = volatility;
        }
        return volatilities;
    }

    private void setBranchProbabilities(final RateLatticeNode[][] levels) {
        for (int k = 0; k < levels.length - 1; k++) {
            for (int j = 0; j <= k; j++) {
                final double p = firstBranchProbability.applyAsDouble(k, j);
                if (!(p >= 0.0 && p <= 1.0)) {
                    throw new IllegalArgumentException("firstBranchProbability: " + p + " at level " + k
                            + ", position " + j + " is not in [0, 1]");
                }
                levels[k][j].setFirstBranchProbability(p);
            }
        }
    }

    /** The calibration of F-007 design section 3. */
    private void calibrate(final RateLatticeNode[][] levels, final double[] volatilities) {
        final InterestRateBasis basis = rateCurve.getBasis();
        final LocalDate root = getLevelDate(0);
        final RateLatticeNode rootNode = levels[0][0];
        rootNode.setStatePrice(1.0);
        rootNode.setWeight(1.0);
        double levelTarget = 1.0;

        for (int k = 0; k < levels.length - 1; k++) {
            final RateLatticeNode[] nodes = levels[k];
            final LocalDate date = getLevelDate(k);
            final LocalDate targetDate = getLevelDate(k + 1);
            final double step = getLevelYears(k + 1) - getLevelYears(k);
            final double target = rateCurve.discountFactor(root, targetDate);
            if (!(target > 0.0) || Double.isInfinite(target)) {
                throw new LatticeCalibrationException(k, date, targetDate, target,
                        "the discount factor is not finite and positive", null);
            }

            final double spacing = k == 0 ? 0.0 : volatilities[k] * Math.sqrt(getLevelYears(k) / k);
            final double[] factors = new double[k + 1];
            final double[] statePrices = new double[k + 1];
            for (int j = 0; j <= k; j++) {
                factors[j] = Math.exp((k - 2 * j) * spacing);
                statePrices[j] = nodes[j].getStatePrice();
            }
            final LevelFunction function = new LevelFunction(basis, statePrices, factors, step, target);
            final double centralRate = solveLevel(function, forwardRate(basis, levelTarget, target, step), k, date,
                    targetDate, target);

            for (int j = 0; j <= k; j++) {
                final RateLatticeNode node = nodes[j];
                final double rate = centralRate * factors[j];
                final double discount = basis.discountFactor(rate, step);
                node.setForwardRate(rate);
                node.setDiscount(discount);
                node.setSpotDiscount(node.getWeight() > 0.0 ? node.getStatePrice() * discount / node.getWeight()
                        : 0.0);
            }
            propagate(levels, k);
            levelTarget = target;
        }

        for (final RateLatticeNode node : levels[levels.length - 1]) {
            node.setForwardRate(0.0);
            node.setDiscount(1.0);
            node.setSpotDiscount(node.getWeight() > 0.0 ? node.getStatePrice() / node.getWeight() : 0.0);
        }
    }

    /** The state prices and weights of level k + 1, from those of level k, its discounts and its branches. */
    private static void propagate(final RateLatticeNode[][] levels, final int k) {
        for (final RateLatticeNode child : levels[k + 1]) {
            child.setStatePrice(0.0);
            child.setWeight(0.0);
        }
        for (final RateLatticeNode node : levels[k]) {
            final List<RateLatticeNode> children = node.getChildren();
            for (int c = 0; c < children.size(); c++) {
                final RateLatticeNode child = children.get(c);
                final double p = node.getBranchProbability(c);
                child.setStatePrice(child.getStatePrice() + node.getStatePrice() * p * node.getDiscount());
                child.setWeight(child.getWeight() + node.getWeight() * p);
            }
        }
    }

    /** The forward rate over the step, the bracket's starting point, or 0 if the basis cannot imply one. */
    private static double forwardRate(final InterestRateBasis basis, final double levelTarget, final double target,
            final double step) {
        try {
            final double rate = basis.impliedRate(levelTarget / target, step);
            return Double.isFinite(rate) ? rate : 0.0;
        } catch (final IllegalArgumentException | SolverException ignored) {
            return 0.0;
        }
    }

    /** Brackets the level's central rate and solves for it (F-007 design section 3, "The bracket", "The solver"). */
    private static double solveLevel(final LevelFunction function, final double forward, final int k,
            final LocalDate date, final LocalDate targetDate, final double target) {
        final double start = domainStart(function, forward);
        final double atStart = function.value(start);
        if (Double.isNaN(atStart)) {
            throw new LatticeCalibrationException(k, date, targetDate, target,
                    "the level's discount at " + start + " is not a number", null);
        }
        if (atStart == 0.0) {
            return start;
        }
        // f is decreasing: the root is above the start where f is positive there, and below it where negative.
        final boolean rootAbove = atStart > 0.0;
        final double end = searchEnd(function, start, rootAbove ? 1.0 : -1.0, k, date, targetDate, target);
        final double lo = rootAbove ? start : end;
        final double hi = rootAbove ? end : start;

        final SolverConfig config = CALIBRATION_SOLVER_CONFIG;
        try {
            return RootSolvers.solve("lattice level", DifferentiableFunction.lessTarget(function, 0.0), config,
                    SolverMethod.NEWTON_BISECTION, lo, hi, start);
        } catch (final SolverException e) {
            throw new LatticeCalibrationException(k, date, targetDate, target, "the solver did not converge in ["
                    + lo + ", " + hi + "]", e);
        }
    }

    /** A start inside the domain: the forward rate, halved toward 0 until it is inside. 0 always is. */
    private static double domainStart(final LevelFunction function, final double forward) {
        double start = forward;
        for (int i = 0; i < MAX_BRACKET_STEPS && !function.inDomain(start); i++) {
            start /= 2.0;
        }
        return function.inDomain(start) ? start : 0.0;
    }

    /**
     * Searches from the start in a direction for the other end of the bracket, where f has the opposite sign: the
     * width doubles while f keeps its sign. Once a point leaves the domain, the search bisects between it and the
     * last point inside, so that it approaches the domain's bound from inside, where f tends to +&infin; at the lower
     * end. At an upper end (simple discounting) f need not change sign, and the search then fails (F-007 design
     * section 3). Package-private for its test.
     */
    static double searchEnd(final LevelFunction function, final double start, final double direction,
            final int k, final LocalDate date, final LocalDate targetDate, final double target) {
        final double startSign = Math.signum(function.value(start));
        double inside = start;
        double outside = Double.NaN;
        double width = Math.max(MIN_BRACKET_WIDTH, Math.abs(start));
        int doublings = 0;
        int midpoints = 0;
        while (doublings <= MAX_BRACKET_STEPS && midpoints <= MAX_BRACKET_STEPS) {
            final double candidate = Double.isNaN(outside) ? start + direction * width
                    : 0.5 * inside + 0.5 * outside;
            if (function.inDomain(candidate)) {
                final double value = function.value(candidate);
                if (Double.isNaN(value)) {
                    throw new LatticeCalibrationException(k, date, targetDate, target,
                            "the level's discount at " + candidate + " is not a number", null);
                }
                if (value == 0.0 || Math.signum(value) != startSign) {
                    return candidate;
                }
                inside = candidate;
                if (Double.isNaN(outside)) {
                    width *= 2.0;
                    doublings++;
                } else {
                    midpoints++;
                }
            } else {
                outside = candidate;
                midpoints++;
            }
        }
        throw new LatticeCalibrationException(k, date, targetDate, target, "no bracket for the level's rate was "
                + "found from " + start, null);
    }

    /**
     * The level's function of its central rate x: the sum over its nodes of the state price times the one-step
     * discount factor at x times the node's factor, less the target. Package-private for the test of
     * searchEnd.
     */
    static final class LevelFunction extends DerivativeStructureFunction {

        private final InterestRateBasis basis;
        private final double[] statePrices;
        private final double[] factors;
        private final double step;
        private final double target;

        LevelFunction(final InterestRateBasis basisArg, final double[] statePricesArg, final double[] factorsArg,
                final double stepArg, final double targetArg) {
            this.basis = basisArg;
            this.statePrices = statePricesArg;
            this.factors = factorsArg;
            this.step = stepArg;
            this.target = targetArg;
        }

        /** Whether every node's rate at the central rate x is in the basis's domain over the step. */
        boolean inDomain(final double x) {
            if (!Double.isFinite(x)) {
                return false;
            }
            for (final double factor : factors) {
                if (!basis.allowsRate(x * factor, step)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public double value(final double x) {
            double sum = 0.0;
            for (int j = 0; j < factors.length; j++) {
                sum += statePrices[j] * basis.discountFactor(x * factors[j], step);
            }
            return sum - target;
        }

        @Override
        protected DerivativeStructure valueOfVariable(final DerivativeStructure x) {
            DerivativeStructure sum = x.getFactory().constant(0.0);
            for (int j = 0; j < factors.length; j++) {
                sum = sum.add(basis.discountFactor(x.multiply(factors[j]), step).multiply(statePrices[j]));
            }
            return sum.subtract(target);
        }
    }

    /**
     * Gets the rate curve used to build the lattice.
     *
     * @return the rate curve used to build the lattice.
     */
    public ZeroRateCurve getRateCurve() {
        return rateCurve;
    }

    /**
     * Returns the volatility path used to build the lattice.
     *
     * @return the volatilityPath
     */
    public FactorPath<Double> getVolatility() {
        return volatilityPath;
    }

    /**
     * Gets the interest rate basis for the rates in the lattice.
     * @return the interest rate basis.
     */
    public InterestRateBasis getRateBasis() {
        return rateCurve.getBasis();
    }
}
