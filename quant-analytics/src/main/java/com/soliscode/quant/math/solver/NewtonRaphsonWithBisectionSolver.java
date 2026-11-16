package com.soliscode.quant.math.solver;

import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.hipparchus.analysis.solvers.AbstractUnivariateDifferentiableSolver;
import org.hipparchus.exception.LocalizedCoreFormats;
import org.hipparchus.exception.MathIllegalArgumentException;
import org.hipparchus.exception.MathIllegalStateException;
import org.hipparchus.util.FastMath;

/**
 * Newton-Raphson solver kept inside a bracket, falling back to bisection where a Newton step would leave it.
 *
 * <p>The interval {@code [min, max]} must bracket a root: the function must have opposite signs at its two ends, or
 * be zero at one of them. Each point the solver evaluates becomes the lower or upper bound of the bracket, by the
 * sign of the function there, so the bracket always holds a root and only shrinks. From each point the solver takes
 * a Newton step when the derivative's magnitude is at least the absolute accuracy and the step lands strictly
 * inside the bracket, and bisects the bracket otherwise. A start value outside the interval is replaced by its
 * midpoint. The midpoint is computed as {@code 0.5 * a + 0.5 * b}, which does not overflow for any finite bounds,
 * so the interval may span every finite double. This is the method of {@code rtsafe} in W. H. Press et al.,
 * <i>Numerical Recipes</i>, 3rd ed., Cambridge University Press, 2007, section 9.4.
 *
 * <p>The solver returns:
 * <ul>
 *   <li>a point where the function is exactly zero, an end of the interval included;</li>
 *   <li>the Newton estimate, when a Newton step moves the estimate by at most the absolute accuracy;</li>
 *   <li>the midpoint of the bracket, when a bisection step finds the bracket no wider than the absolute accuracy.</li>
 * </ul>
 *
 * <p>The solver uses only the absolute accuracy, not the relative or function-value accuracy it inherits. An
 * absolute accuracy below the spacing of doubles near the root cannot be met, and the evaluations run out.
 *
 * <p>When it does not converge it throws, and never returns an estimate. Each failure is a Hipparchus
 * {@link MathIllegalArgumentException} or {@link MathIllegalStateException}, told apart by its
 * {@link LocalizedCoreFormats} specifier ({@code getSpecifier()}):
 * <ul>
 *   <li>{@code ENDPOINTS_NOT_AN_INTERVAL}, an argument exception, when {@code min >= max};</li>
 *   <li>{@code NOT_BRACKETING_INTERVAL}, an argument exception, when the function has the same sign at both ends of
 *       the interval;</li>
 *   <li>{@code NOT_FINITE_NUMBER}, an argument exception, when the function's value is NaN at a point it evaluates,
 *       an end of the interval included; the point is the exception's second part ({@code getParts()[1]});</li>
 *   <li>{@code MAX_COUNT_EXCEEDED}, a state exception, when the evaluations run out before it converges. The two
 *       ends of the interval each count as an evaluation.</li>
 * </ul>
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
     *
     * @throws MathIllegalArgumentException if {@code min >= max} ({@code ENDPOINTS_NOT_AN_INTERVAL}), if the function
     *     has the same sign at both ends of the interval ({@code NOT_BRACKETING_INTERVAL}), or if the function's value
     *     is NaN at a point the solver evaluates ({@code NOT_FINITE_NUMBER})
     * @throws MathIllegalStateException if the evaluations run out before the solver converges
     *     ({@code MAX_COUNT_EXCEEDED})
     */
    @Override
    protected double doSolve() throws MathIllegalArgumentException, MathIllegalStateException {

        final double absoluteAccuracy = getAbsoluteAccuracy();
        double min = getMin();
        double max = getMax();
        verifyInterval(min, max);

        final double yMin = requireNotNaN(computeObjectiveValue(min), min);
        if (yMin == 0.0) {
            return min;
        }
        final double yMax = requireNotNaN(computeObjectiveValue(max), max);
        if (yMax == 0.0) {
            return max;
        }
        // Signs are compared, not multiplied: a product of two tiny values can underflow to zero.
        final boolean negativeAtMin = yMin < 0.0;
        if (negativeAtMin == (yMax < 0.0)) {
            throw new MathIllegalArgumentException(LocalizedCoreFormats.NOT_BRACKETING_INTERVAL, min, max, yMin, yMax);
        }

        double x0 = getStartValue();
        if (!(x0 > min && x0 < max)) {
            x0 = midpoint(min, max);
        }

        while (true) {
            final DerivativeStructure y0 = computeObjectiveValueAndDerivative(x0);
            final double value = requireNotNaN(y0.getValue(), x0);
            if (value == 0.0) {
                return x0;
            }

            // The point just evaluated becomes the bound on its own side of the root.
            if ((value < 0.0) == negativeAtMin) {
                min = x0;
            } else {
                max = x0;
            }

            final double derivative = y0.getPartialDerivative(1);
            final double newton = x0 - value / derivative;
            if (FastMath.abs(derivative) >= absoluteAccuracy && newton > min && newton < max) {
                if (FastMath.abs(newton - x0) <= absoluteAccuracy) {
                    return newton;
                }
                x0 = newton;
            } else {
                final double midpoint = midpoint(min, max);
                if (FastMath.abs(max - min) <= absoluteAccuracy) {
                    return midpoint;
                }
                x0 = midpoint;
            }
        }
    }

    /**
     * Returns the midpoint of two finite values without overflow. {@code (a + b) / 2}, the Commons Math midpoint,
     * overflows to infinity when both are above {@code Double.MAX_VALUE / 2}.
     *
     * @param a one value
     * @param b the other value
     * @return their midpoint
     */
    private static double midpoint(final double a, final double b) {
        return 0.5 * a + 0.5 * b;
    }

    /**
     * Returns a value of the function, refusing NaN, whose sign cannot place the point on either side of the root.
     *
     * @param value the function's value
     * @param x the point it was evaluated at
     * @return {@code value}
     * @throws MathIllegalArgumentException if {@code value} is NaN ({@code NOT_FINITE_NUMBER})
     */
    private static double requireNotNaN(final double value, final double x) {
        if (Double.isNaN(value)) {
            throw new MathIllegalArgumentException(LocalizedCoreFormats.NOT_FINITE_NUMBER, value, x);
        }
        return value;
    }
}
