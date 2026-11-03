package com.soliscode.quant.math.solver;

import com.soliscode.quant.core.util.Preconditions;

/**
 * Configuration for a numerical solver.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class SolverConfig {

    private final double accuracy;
    private final int maxEvals;
    private final double minValue;
    private final double maxValue;

    /**
     * Creates a configuration with a specified accuracy but no limit on the number of evaluations or the value of the
     * result.
     *
     * @param accuracy the required accuracy for the result.
     */
    public SolverConfig(final double accuracy) {
        this(accuracy, Integer.MAX_VALUE, Double.MIN_VALUE, Double.MAX_VALUE);
    }

    /**
     * Creates a configuration with a specified accuracy and max evaluations, but no limit on the value of the result.
     *
     * @param accuracy the required accuracy for the result.
     * @param maxEvals the maximum number of evaluation to perform before failing to solve.
     */
    public SolverConfig(final double accuracy, final int maxEvals) {
        this(accuracy, maxEvals, Double.MIN_VALUE, Double.MAX_VALUE);
    }

    /**
     * Creates a configuration with a specified accuracy and max evaluations and a range limit for the result.
     *
     * @param accuracy the required accuracy for the result.
     * @param maxEvals the maximum number of evaluation to perform before failing to solve.
     * @param minValue the minimum value for the result.
     * @param maxValue the maximum value for the result.
     */
    public SolverConfig(final double accuracy, final int maxEvals, final double minValue, final double maxValue) {
        Preconditions.notNegative(maxEvals);
        this.accuracy = Math.abs(accuracy);
        this.maxEvals = maxEvals;
        this.minValue = minValue;
        this.maxValue = maxValue;
    }

    /**
     * Gets the accuracy for the configuration.
     *
     * @return the accuracy.
     */
    public final double getAccuracy() {
        return accuracy;
    }

    /**
     * Gets the maximum allowed evaluations for the configuration.
     *
     * @return the maximum evaluations.
     */
    public final int getMaxEvals() {
        return maxEvals;
    }

    /**
     * Gets the minimum allowed value for the configuration.
     *
     * @return the minimum value for the result.
     */
    public final double getMinValue() {
        return minValue;
    }

    /**
     * Gets the maximum allowed value for the configuration.
     *
     * @return the maximum value for the result.
     */
    public final double getMaxValue() {
        return maxValue;
    }
}
