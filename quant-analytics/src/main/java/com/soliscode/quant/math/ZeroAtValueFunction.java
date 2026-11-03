package com.soliscode.quant.math;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;
import com.soliscode.quant.core.util.Preconditions;

/**
 * This class converts a {@code UnivariateDifferentiableFunction} into a function that returns
 * zero at a target value. This is used to provide a function to a solver that is designed to
 * optimize for a zero return value.
 */
public class ZeroAtValueFunction implements UnivariateDifferentiableFunction {

    private final double value;
    private final UnivariateDifferentiableFunction function;

    /**
     * Fields constructor for a {@code ZeroAtValueFunction}.
     *
     * @param value the target value to return zero for.
     * @param function the function to be converted.
     * @throws NullPointerException if the {@code function} argument is null.
     */
    public ZeroAtValueFunction(final double value, final UnivariateDifferentiableFunction function) {
        Preconditions.notNull(function);
        this.value = value;
        this.function = function;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double value(final double x) {
        return function.value(x) - value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure value(final DerivativeStructure t) throws DimensionMismatchException {
        return function.value(t).subtract(value);
    }
}
