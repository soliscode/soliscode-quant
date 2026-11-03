package com.soliscode.quant.model;

import com.soliscode.quant.core.util.Preconditions;

import java.time.LocalDate;

/**
 * Factor path for factors with a constant value for all dates.
 *
 * @param <T> the type of the factor value.
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ConstantFactorPath<T> implements FactorPath<T> {
    private final T factor;

    /**
     * Construct a factor path with a constant value.
     * @param factor The constant value of the factor.
     */
    public ConstantFactorPath(final T factor) {
        Preconditions.notNull(factor);
        this.factor = factor;
    }

    /**
     * {@inheritDoc}
     * This method will always return the same value for any date.
     */
    @Override
    public T getAtDate(final LocalDate date) {
        return factor;
    }

    /**
     * {@inheritDoc}
     * @return {@code true}.
     */
    @Override
    public boolean isConstant() {
        return true;
    }
}
