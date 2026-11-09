package com.soliscode.quant.model.lattice;

import java.time.LocalDate;
import java.util.List;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.analysis.solvers.NewtonRaphsonSolver;
import org.apache.commons.math3.exception.DimensionMismatchException;
import org.jspecify.annotations.Nullable;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.math.ZeroAtValueFunction;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * A binomial lattice of interest rates constructed from a rate curve. The lattice is constructed by
 * providing dates for each level of the tree. These dates must be provided in increasing order. Normally,
 * these dates represent equal time-steps, but the lattice will handle any set of sequential dates.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class RateLattice extends AbstractLattice<Double, RateLatticeNode> {

    private static final SolverConfig DEFAULT_SOLVER_CONFIG = BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG;

    private final ZeroRateCurve rateCurve;
    private final FactorPath<Double> volatilityPath;

    /**
     * Constructs a binomial lattice from a sequential set of dates and a rate curve.
     *
     * @param levelDates the dates that go with each level of the lattice.
     * @param rateCurveArg the rate curve used to build the lattice.
     * @param volatilityPathArg the volatilities used to build the lattice.
     */
    public RateLattice(final List<LocalDate> levelDates, final ZeroRateCurve rateCurveArg,
            final FactorPath<Double> volatilityPathArg) {
       super(levelDates, rateCurveArg.getBasis().getDayCount());
       this.rateCurve = rateCurveArg;
       this.volatilityPath = volatilityPathArg;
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

    private class WgtAvgDiscount implements UnivariateDifferentiableFunction {

        private final RateLatticeNode[][] levels;
        private final int level;
        private final double timeStep;
        private final double volatility;
        private final RateLatticeNode[] nodes;
        private final InterestRateBasis basis;

        WgtAvgDiscount(final RateLatticeNode[][] levelsArg, final int levelArg, final double timeStepArg,
                final double volatilityArg) {
            this.levels = levelsArg;
            this.level = levelArg;
            this.timeStep = timeStepArg;
            this.volatility = volatilityArg;
            this.nodes = levelsArg[levelArg];
            this.basis = rateCurve.getBasis();
        }

        @Override
        public double value(final double highRate) {
            double wgtAvgDiscount = 0.0;
            for (int i = 0; i < nodes.length; i++) {
                double parentDf = avgParentSpotDiscount(levels, level, i);
                double stepRate = highRate / Math.exp(i * 2.0 * timeStep * volatility);
                double stepDf = basis.discountFactor(stepRate, timeStep);
                double nodeDf = stepDf * parentDf;
                wgtAvgDiscount += (nodeDf * nodes[i].getWeight());
            }
            return wgtAvgDiscount;
        }

        @Override
        public DerivativeStructure value(final DerivativeStructure highRate) throws DimensionMismatchException {
            DerivativeStructure wgtAvgDiscount = highRate.createConstant(0.0);
            for (int i = 0; i < nodes.length; i++) {
                double parentDf = avgParentSpotDiscount(levels, level, i);
                DerivativeStructure stepRate = highRate.divide(Math.exp(i * 2.0 * timeStep * volatility));
                DerivativeStructure stepDf = basis.discountFactor(stepRate, timeStep);
                DerivativeStructure nodeDf = stepDf.multiply(parentDf);
                wgtAvgDiscount = wgtAvgDiscount.add(nodeDf.multiply(nodes[i].getWeight()));
            }
            return wgtAvgDiscount;
        }
    }

    private static double avgParentSpotDiscount(final RateLatticeNode[][] levels, final int lvl, final int pos) {
        RateLatticeNode[] parents = levels[lvl - 1];
        if (pos == 0) {
            return parents[0].getSpotDiscount();
        } else if (pos == parents.length) {
            return parents[parents.length - 1].getSpotDiscount();
        } else {
            return (parents[pos - 1].getSpotDiscount() + parents[pos].getSpotDiscount()) / 2;
        }
    }

    /**
     * {@inheritDoc}
     * For a rate lattice, this method will initialize the rates at each node in the lattice, as
     * well as the weights for each node.
     *
     * @param levels the triangular array of lattice nodes.
     * @throws IllegalArgumentException if the lattice node array is empty.
     */
    @Override
    protected void initNodes(final RateLatticeNode[][] levels) {
        super.initNodes(levels);
        if (levels.length == 0) {
            throw new IllegalArgumentException("Cannot initialize an empty lattice.");
        }
        initNodeWeights(levels);
        initNodeRates(levels);
    }

    private void initNodeRates(final RateLatticeNode[][] levels) {
        double accuracy = DEFAULT_SOLVER_CONFIG.getAccuracy();

        // Initialize other node levels
        double prevMaxRate = 0.0;
        for (int lvl = 0; lvl < levels.length - 1; lvl++) {
            RateLatticeNode[] nodes = levels[lvl];
            double time = getLevelYears(lvl);
            double childTime = getLevelYears(lvl + 1);
            double spotDiscount = rateCurve.discountFactor(0.0, childTime, 0.0);

            // Figure out the initial guess for the high rate for this lattice level
            double forwardRate = rateCurve.forwardRate(time, childTime - time);
            if (nodes.length == 1) {
                RateLatticeNode root = nodes[0];
                root.setForwardRate(forwardRate);
                root.setDiscount(spotDiscount);
                root.setSpotDiscount(spotDiscount);
            } else {
                double volatility = volatilityPath.getAtDate(getLevelDate(lvl));
                double nodesUp = nodes.length / 2.0;

                double highRateGuess;
                if (forwardRate > 0.0) {
                    highRateGuess = forwardRate * Math.exp(2 * nodesUp * volatility);
                } else {
                    highRateGuess = forwardRate / Math.exp(2 * nodesUp * volatility);
                }

                // Compute min and max for the high rate
                double highRateMax = Math.max(highRateGuess * Math.exp(2.0 * volatility), prevMaxRate);
                double highRateMin = Math.max(highRateGuess / Math.exp(2.0 * volatility), 0.0);
                double timeStep = childTime - time;

                WgtAvgDiscount spotDiscountFunc = new WgtAvgDiscount(levels, lvl, timeStep, volatility);
                ZeroAtValueFunction rootFunc = new ZeroAtValueFunction(spotDiscount, spotDiscountFunc);
                NewtonRaphsonSolver solver = new NewtonRaphsonSolver(accuracy);
                int maxEvals = DEFAULT_SOLVER_CONFIG.getMaxEvals();
                try {
                    double highRate = solver.solve(maxEvals, rootFunc, highRateMin, highRateMax, highRateGuess);
                    for (int pos = 0; pos < nodes.length; pos++) {
                        RateLatticeNode node = nodes[pos];
                        node.setForwardRate(highRate / Math.exp(pos * 2.0 * volatility));
                        node.setDiscount(rateCurve.getBasis().discountFactor(node.getForwardRate(), timeStep));
                        node.setSpotDiscount(avgParentSpotDiscount(levels, lvl, pos) * node.getDiscount());
                    }
                    prevMaxRate = highRateMax;
                } catch (final Exception e) {
                    throw new RuntimeException("Failed to build lattice level " + lvl + " for spot rate "
                            + rateCurve.getAtYear(time) + ", guess = " + highRateGuess + ", min = " + highRateMin
                            + ", max = " + highRateMax, e);
                }
            }
        }
    }

    private void initNodeWeights(final RateLatticeNode[][] levels) {
        RateLatticeNode root = levels[0][0];
        root.setWeight(1.0);
        for (final RateLatticeNode[] level : levels) {
            for (final RateLatticeNode node : level) {
                for (final RateLatticeNode child : node.getChildren()) {
                    child.setWeight(child.getWeight() + node.getWeight() / 2);
                }
            }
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
