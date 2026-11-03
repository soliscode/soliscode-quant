package com.soliscode.quant.model;

import com.soliscode.quant.core.util.Preconditions;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.time.daycount.DayCount;

import java.time.LocalDate;
import java.util.function.Function;

/**
 * A factor path that can represent different factor value for every date.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ContinuousFactorPath implements FactorPath<Double> {

    private final Function<Double, Double> factors;
    private final LocalDate baseDate;
    private final DayCount dayCount;

    /**
     * Fields constructor for {@code ContinuousFactorPath} using an underlying function.
     *
     * @param factors the underlying representation of the factors.
     * @param baseDate the base date for the factor path.
     * @param dayCount the day count convention used to convert the factor dates to time in years.
     * @throws NullPointerException if the {@code Factors}, {@code baseDate}. or {@code dayCount} arguments are null.
     */
    public ContinuousFactorPath(final Curve factors, final LocalDate baseDate, final DayCount dayCount) {
        Preconditions.notNull(factors, baseDate, dayCount);
        this.factors = factors.asFunction();
        this.baseDate = baseDate;
        this.dayCount = dayCount;
    }

    /**
     * Fields constructor for {@code ContinuousFactorPath} using an underlying curve.
     *
     * @param factors the underlying representation of the factors.
     * @param baseDate the base date for the factor path.
     * @param dayCount the day count convention used to convert the factor dates to time in years.
     * @throws NullPointerException if the {@code Factors}, {@code baseDate}. or {@code dayCount} arguments are null.
     */
    public ContinuousFactorPath(final Function<Double, Double> factors, final LocalDate baseDate,
            final DayCount dayCount) {
        Preconditions.notNull(factors, baseDate, dayCount);
        this.factors = factors;
        this.baseDate = baseDate;
        this.dayCount = dayCount;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Double getAtDate(final LocalDate date) {
        final double years = dayCount.yearFraction(baseDate, date);
        return factors.apply(years);
    }

    /**
     * {@inheritDoc}
     * @return {@code false}.
     */
    @Override
    public boolean isConstant() {
        return false;
    }

    /**
     * Gets the underlying factor representation.
     *
     * @return the underlying factor representation.
     */
    public Function<Double, Double> getFactors() {
        return factors;
    }
}
