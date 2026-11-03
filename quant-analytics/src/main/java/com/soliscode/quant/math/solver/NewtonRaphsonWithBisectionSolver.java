package com.soliscode.quant.math.solver;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.solvers.AbstractUnivariateDifferentiableSolver;
import org.apache.commons.math3.analysis.solvers.UnivariateSolverUtils;
import org.apache.commons.math3.exception.TooManyEvaluationsException;
import org.apache.commons.math3.util.FastMath;

/**
 * Numeric Solver that adds a bisection step when the value goes out of bounds.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class NewtonRaphsonWithBisectionSolver extends AbstractUnivariateDifferentiableSolver {

    /** Default absolute accuracy. */
    private static final double DEFAULT_ABSOLUTE_ACCURACY = 1e-6;

    /**
     * Construct a solver.
     */
    public NewtonRaphsonWithBisectionSolver() {
        this(DEFAULT_ABSOLUTE_ACCURACY);
    }

    /**
     * Construct a solver with a specified accuracy.
     *
     * @param absoluteAccuracy Absolute accuracy.
     */
    public NewtonRaphsonWithBisectionSolver(final double absoluteAccuracy) {
        super(absoluteAccuracy);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double doSolve() throws TooManyEvaluationsException {

        final double startValue = getStartValue();
        final double absoluteAccuracy = getAbsoluteAccuracy();
        double min = getMin();
        double max = getMax();
        double x0 = startValue;

        DerivativeStructure yMin = computeObjectiveValueAndDerivative(min);

        while (true) {
            final DerivativeStructure y0 = computeObjectiveValueAndDerivative(x0);

            if (FastMath.abs(y0.getPartialDerivative(1)) < absoluteAccuracy || x0 < min || x0 > max) {

                // When application of the derivative fails top converge, perform a bisection step
                if (FastMath.abs(min - max) <= absoluteAccuracy) {
                    return x0;
                }
                double x1 = UnivariateSolverUtils.midpoint(min, max);
                DerivativeStructure y1 = computeObjectiveValueAndDerivative(min);

                // Adjust brackets based upon new guess
                if (y1.getValue() * yMin.getValue() > 0) {
                    // max and m bracket the root.
                    min = x1;
                    yMin = y1;
                } else {
                    // min and m bracket the root.
                    max = x1;
                }
                x0 = UnivariateSolverUtils.midpoint(min, max);

            } else {
                // Use the derivative to estimate a new root
                double x1 = x0 - (y0.getValue() / y0.getPartialDerivative(1));

                // Check for convergence after estimation
                if (FastMath.abs(x1 - x0) <= absoluteAccuracy) {
                    return x1;
                }
                x0 = x1;

                // Adjust brackets based upon new guess
                if (y0.getValue() * yMin.getValue() > 0) {
                    // max and m bracket the root.
                    min = x0;
                    yMin = y0;
                } else {
                    // min and m bracket the root.
                    max = x0;
                }
            }
        }
    }


}
