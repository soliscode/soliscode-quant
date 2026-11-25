/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import java.time.LocalDate;
import java.util.Objects;

import org.hipparchus.analysis.differentiation.DerivativeStructure;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.calc.CashflowZSpreadCalculations;
import com.soliscode.quant.instrument.FixedRateBond;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * Models a curve of zero rates. A zero rate curve, also known as a spot rate curve or yield curve, is a graphical
 * representation of interest rates for financial instruments with different maturities. It shows the relationship
 * between the interest rate (or yield) and the time to maturity for zero-coupon bonds.
 * <p>
 * This class provides, in addition to the zero rates at different maturities, two kinds of calculation that utilize
 * the zero rate curve:
 * <ul>
 * <li>Discount Factors</li>
 * <li>Forward Rates</li>
 * </ul>
 * These calculation are provided between any two points represented by the curve. This class is generally used
 * for discounting cashflows when calculating the present value of a security. It is provided as an input to
 * {@link FixedRateBond#presentValueFromZSpread(LocalDate, double, ZeroRateCurve)}. To see how it is used, see
 * {@link CashflowZSpreadCalculations}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ZeroRateCurve extends AbstractRateCurve {

    /**
     * Fields constructor for {@code ZeroRateCurve}. This constructor allows the use of different curve implementations,
     * including discrete curve points with various interpolation and extrapolation methods as well as continuous
     * (functional) representations.
     *
     * @param rates       The underlying curve of rate values.
     * @param basis       The interest rate basis for the zero rates.
     * @param settleDate  The settlement date for the curve.
     */
    public ZeroRateCurve(final Curve rates, final InterestRateBasis basis, final LocalDate settleDate) {
        super(rates, basis, settleDate);
    }

    /**
     * Computes the discount factor that can be used to discount a cashflow from a future date to a settlement date
     * using the zero rates and a spread.
     * <p>
     * For periodic compounding, the discount factor formula is:
     * <p>
     * \( D = \Large \frac{(1 + {r_s/n})^{n t_s}}{(1 + {r_f/n})^{n t_f}} \)
     * <ul>
     * <li>\( D \) = The discount factor</li>
     * <li>\( r_s \) = The annual interest rate at the settlement date</li>
     * <li>\( r_f \) = The annual interest rate at the future cashflow date</li>
     * <li>\( n \) = The number of times that interest is compounded per year</li>
     * <li>\( t_s \) = The time in years to the settlement date</li>
     * <li>\( t_f \) = the time in years to the future cashflow date</li>
     * </ul>
     *
     * @param settleDate    The settlement date to discount the cashflow to.
     * @param futureDate    The future date of the cashflow.
     * @return the discount factor to discount from the future date to the settlement date.
     */
    public final double discountFactor(final LocalDate settleDate, final LocalDate futureDate) {
        return discountFactor(settleDate, futureDate, 0.0);
    }

    /**
     * Computes the discount factor that can be used to discount a cashflow from a future date to a settlement date
     * using the zero rates and a spread.
     * <p>
     * For periodic compounding, the discount factor formula is:
     * <p>
     * \( D = \Large \frac{(1 + \frac{r_s + z}{n})^{n t_s}}{(1 + \frac{r_f + z}{n})^{n t_f}} \)
     * <ul>
     * <li>\( D \) = The discount factor</li>
     * <li>\( r_s \) = The annual interest rate at the settlement date</li>
     * <li>\( r_f \) = The annual interest rate at the future cashflow date</li>
     * <li>\( z \) = The spread applied to the zero coupon rates
     * <li>\( n \) = The number of times that interest is compounded per year</li>
     * <li>\( t_s \) = The time in years to the settlement date</li>
     * <li>\( t_f \) = the time in years to the future cashflow date</li>
     * </ul>
     *
     * @param settleDate    The settlement date to discount the cashflow to.
     * @param futureDate    The future date of the cashflow.
     * @param spread        A spread to apply to the zero rates.
     * @return the discount factor to discount from the future date to the settlement date.
     */
    public final double discountFactor(final LocalDate settleDate, final LocalDate futureDate, final double spread) {
        double discountFactor = getBasis().discountFactor(getAtDate(futureDate) + spread, getBaseDate(), futureDate);
        if (settleDate.isEqual(getBaseDate())) {
            return discountFactor;
        } else {
            return discountFactor
                * getBasis().compoundFactor(getAtDate(settleDate) + spread, getBaseDate(), settleDate);
        }
    }

    /**
     * Computes the discount factor that can be used to discount a cashflow from a number of years in the future to
     * a settlement date using the zero rates and a spread.
     * <p>
     * For periodic compounding, the discount factor formula is:
     * <p>
     * \( D = \Large \frac{(1 + \frac{r_s + z}{n})^{n t_s}}{(1 + \frac{r_f + z}{n})^{n t_f}} \)
     * <ul>
     * <li>\( D \) = The discount factor</li>
     * <li>\( r_s \) = The annual interest rate at the settlement date</li>
     * <li>\( r_f \) = The annual interest rate at the future cashflow date</li>
     * <li>\( z \) = The spread applied to the zero coupon rates
     * <li>\( n \) = The number of times that interest is compounded per year</li>
     * <li>\( t_s \) = The time in years to the settlement date</li>
     * <li>\( t_f \) = the time in years to the future cashflow date</li>
     * </ul>
     *
     * @param settleYears   The number of years until the settlement date.
     * @param futureYears   The number of years until the future cashflow date.
     * @param spread        A spread to apply to the zero rates.
     * @return the discount factor to discount from the future date to the settlement date.
     */
    public final double discountFactor(final double settleYears, final double futureYears, final double spread) {
        double discountFactor = getBasis().discountFactor(getAtYear(futureYears) + spread, futureYears);
        if (settleYears == 0.0) {
            return discountFactor;
        } else {
            return discountFactor * getBasis().compoundFactor(getAtYear(settleYears) + spread, settleYears);
        }
    }

    /**
     * Computes the discount factor that can be used to discount a cashflow from a future date to a settlement date
     * using the zero rates and a spread. This version of the function returns the discount factor and the first n
     * derivatives of future value with respect to the discount rate.
     *
     * @param settleDate    The settlement date to discount the cashflow to.
     * @param futureDate    The future date of the cashflow.
     * @param spread        A spread to apply to the zero rates.
     * @return the discount factor to discount from the future date to the settlement date.
     */
    public final DerivativeStructure discountFactor(final LocalDate settleDate, final LocalDate futureDate,
            final DerivativeStructure spread) {
        DerivativeStructure discountFactor = getBasis().discountFactor(spread.add(getAtDate(futureDate)), getBaseDate(),
                futureDate);
        if (settleDate.isEqual(getBaseDate())) {
            return discountFactor;
        } else {
            return discountFactor.multiply(
                    getBasis().compoundFactor(spread.add(getAtDate(settleDate)), getBaseDate(), settleDate));
        }
    }

    /**
     * Computes the forward rate at a time in the future for a given tenor: the rate from {@code forwardYears} to
     * {@code forwardYears + tenorYears}. For example, to calculate the 3-year rate 2 years forward in the future (the
     * rate from 2 to 5 years):
     * ```java
     *     double rate = rateCurve.forwardRate(2.0, 3.0);
     * ```
     * The rate is computed using the same basis as the original rate: with zero rates R(t), it is the rate F over the
     * tenor for which compounding at R(start) to the start and then at F to the end gives the same factor as
     * compounding at R(end) to the end.
     *
     * @param forwardYears The number of years forward to calculate the rate.
     * @param tenorYears   The tenor of the rate (i.e. 2Y rate, 3Y rate, 5Y rate, etc.)
     * @return The forward rate.
     * @throws IllegalArgumentException if {@code tenorYears} is not greater than zero.
     */
    public double forwardRate(final double forwardYears, final double tenorYears) {
        requirePositiveTenor(tenorYears);
        double endYears = forwardYears + tenorYears;
        return getBasis().forwardRate(getAtYear(forwardYears), forwardYears, getAtYear(endYears), endYears);
    }

    /**
     * Computes the forward rate between two dates: the rate from {@code forwardDate} to {@code endDate}. The rate is
     * computed using the same basis as the original rate.
     *
     * @param forwardDate The forward date, where the rate starts.
     * @param endDate     The date the rate ends.
     * @return The forward rate.
     */
    public final double forwardRate(final LocalDate forwardDate, final LocalDate endDate) {
        return getBasis().forwardRate(getBaseDate(), getAtDate(forwardDate), forwardDate, getAtDate(endDate),
                endDate);
    }

    /**
     * Computes the forward rate at a date in the future for a given tenor: the rate from {@code forwardDate} to
     * {@code tenorYears} after it, in years of the curve's day count. The rate is computed using the same basis as
     * the original rate.
     *
     * @param forwardDate The forward date to calculate the rate for.
     * @param tenorYears  The tenor of the rate, in years.
     * @return The forward rate.
     * @throws IllegalArgumentException if {@code tenorYears} is not greater than zero.
     */
    public final double forwardRate(final LocalDate forwardDate, final double tenorYears) {
        return forwardRate(getBasis().getDayCount().yearFraction(getBaseDate(), forwardDate), tenorYears);
    }

    private static void requirePositiveTenor(final double tenorYears) {
        if (!(tenorYears > 0.0)) {
            throw new IllegalArgumentException("tenorYears must be greater than zero: " + tenorYears);
        }
    }

    // public final ZeroRateCurve forwardCurveAtYears(final double forwardYears) {
    //     LocalDate forwardDate = getBasis().getDayCount().addYearFraction(getBaseDate(), forwardYears);
    //     return forwardCurve(forwardYears, forwardDate);
    // }

    // public final ZeroRateCurve forwardCurveAtDate(final LocalDate forwardDate) {
    //     double forwardYears = getBasis().getDayCount().yearFraction(getBaseDate(), forwardDate);
    //     return forwardCurve(forwardYears, forwardDate);
    // }

    // private ZeroRateCurve forwardCurve(final double forwardYears, final LocalDate forwardDate) {
    //     Curve.Builder builder = getRates().builder();
    //     for (double years : getRates().getKnotXValues()) {
    //         double forwardRate = forwardRate(years + forwardYears, years);
    //         builder.addPoint(years, forwardRate);
    //     }
    //     Curve forwardRates = builder.build();
    //     return new ZeroRateCurve(forwardRates, getBasis(), forwardDate);
    // }

    /**
     * Create a new zero rate curve by shifting this curve forward in time. The base date for the curve is
     * reset to the new date and the rates are not modified, so the curve retains its shape.
     *
     * @param forwardDate the date to move the curve to (the new base date).
     * @return The new zero rate curve.
     */
    public final ZeroRateCurve constantForwardCurve(final LocalDate forwardDate) {
        return new ZeroRateCurve(getRates(), getBasis(), forwardDate);
    }

    /**
     * Creates a new zero rate curve with a different basis. all the rates in this curve are
     * converted to equivalent rate in the new basis. The new curve has this curve's points, at the converted rates,
     * and its interpolation and extrapolation methods.
     *
     * @param newBasis The basis for the new curve.
     * @return A new zero orate curve with the new basis.
     */
    public final ZeroRateCurve withBasis(final InterestRateBasis newBasis) {
        Curve.Builder builder = getRates().builder().clearPoints();
        for (final double years : getRates().getKnotXValues()) {
            double newRate = getBasis().convertRateToBasis(getRates().getY(years), years, newBasis);
            builder.addPoint(years, newRate);
        }
        Curve newRates = builder.build();
        return new ZeroRateCurve(newRates, newBasis, getBaseDate());
    }

    /**
     * Creates a curve whose zero rate at each time is this curve's plus a shift's (F-001 requirements R-19 to R-21,
     * design section 21.1): r(t) + shift(t), in this curve's basis, from its base date. The shift is added to the
     * rates this curve's own {@link #getAtYear(double)} and {@link #getAtDate(LocalDate)} give, so it is exact whatever
     * the interpolation, and a subclass that overrides either lookup is shifted as it values. Every discount factor
     * and forward rate of the new curve reads the shifted lookups; an override of another method of this curve is not
     * carried over. This curve is unchanged.
     *
     * @param shift the shift, at times in years on this curve's day count from its base date.
     * @return the shifted curve.
     * @throws NullPointerException if {@code shift} is null.
     */
    public final ZeroRateCurve shifted(final CurveShift shift) {
        return new Shifted(this, Objects.requireNonNull(shift, "shift"));
    }

    /**
     * A curve shifted: the base curve's lookups plus the shift. Its points, which {@link #withBasis} reads, are the
     * base's raw points shifted.
     */
    private static final class Shifted extends ZeroRateCurve {

        private final ZeroRateCurve base;
        private final CurveShift shift;

        Shifted(final ZeroRateCurve baseArg, final CurveShift shiftArg) {
            super(new ShiftedCurve(baseArg.getRates(), shiftArg), baseArg.getBasis(), baseArg.getBaseDate());
            this.base = baseArg;
            this.shift = shiftArg;
        }

        @Override
        public double getAtYear(final double years) {
            return base.getAtYear(years) + shift.shiftAt(years);
        }

        @Override
        public double getAtDate(final LocalDate date) {
            return base.getAtDate(date) + shift.shiftAt(getDayCount().yearFraction(getBaseDate(), date));
        }
    }

    /**
     * Builder for {@code ZeroRateCurve} objects.
     */
    public static class Builder extends AbstractRateCurve.Builder<Builder, ZeroRateCurve> {

        /**
         * Default constructor for {@code ZeroRateCurve.Builder} objects.
         */
        public Builder() {
            super();
        }

        /**
         * Constructor for a zero rate curve builder that allows the specification of the builder
         * for the underlying curve representation.
         *
         * @param curveBuilder The curve builder to use.
         */
        public Builder(final Curve.Builder curveBuilder) {
            super(curveBuilder);
        }

        /**
         * Copy constructor for {@code ZeroRateCurve.Builder} objects.
         *
         * @param other the builder to copy.
         */
        private Builder(final Builder other) {
            super(other);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder self() {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder copy() {
            return new Builder(this);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final ZeroRateCurve build() {
            InterestRateBasis basis = getBasis().orElse(InterestRateBases.DEFAULT);
            LocalDate baseDate = getBaseDate().orElseThrow(() ->
                new IncompleteBuilderException("Must set a base date")
             );
            return new ZeroRateCurve(getCurveBuilder().build(), basis, baseDate);
        }
    }
}
