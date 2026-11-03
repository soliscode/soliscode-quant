package com.soliscode.quant.model;

import com.soliscode.quant.core.util.Preconditions;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;

import java.time.LocalDate;
import java.util.function.Function;

/**
 * A continuous set of rates over time.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ContinuousRatePath implements RatePath {

    private final Function<Double, Double> rates;
    private final InterestRateBasis basis;
    private final LocalDate baseDate;

    /**
     * Constructor for {@code ContinuousRatePath} objects using an underlying function.
     *
     * @param rates the underlying function that represents the rates.
     * @param baseDate the base date for the rate path.
     * @param basis the interest rate basis for the rates.
     * @throws NullPointerException if the {@code rates}, {@code baseDate}, or {@code basis} arguments are null.
     */
    public ContinuousRatePath(final Curve rates, final LocalDate baseDate, final InterestRateBasis basis) {
        Preconditions.notNull(rates, baseDate, basis);
        this.rates = rates.asFunction();
        this.baseDate = baseDate;
        this.basis = basis;
    }

    /**
     * Constructor for {@code ContinuousRatePath} objects using an underlying curve.
     *
     * @param rates the underlying curve that represents the rates.
     * @param baseDate the base date for the rate path.
     * @param basis the interest rate basis for the rates.
     * @throws NullPointerException if the {@code rates}, {@code baseDate}, or {@code basis} arguments are null.
     */
    public ContinuousRatePath(final Function<Double, Double> rates, final LocalDate baseDate,
            final InterestRateBasis basis) {
        Preconditions.notNull(rates, baseDate, basis);
        this.rates = rates;
        this.baseDate = baseDate;
        this.basis = basis;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Double getAtDate(final LocalDate date) {
        double years = basis.getDayCount().yearFraction(baseDate, date);
        return rates.apply(years);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isConstant() {
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FixedRate getRateAtDate(final LocalDate date) {
        double years = basis.getDayCount().yearFraction(baseDate, date);
        return new FixedRate(rates.apply(years), basis);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FixedRate getRateAtYears(final double years) {
        return new FixedRate(rates.apply(years), basis);
    }

    /**
     * Gets the underlying rate values.
     *
     * @return the underlying rates.
     */
    public Function<Double, Double> getRates() {
        return rates;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public InterestRateBasis getBasis() {
        return basis;
    }
}
