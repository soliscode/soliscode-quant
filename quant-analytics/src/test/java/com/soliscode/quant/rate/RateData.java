package com.soliscode.quant.rate;

import com.soliscode.quant.time.Frequency;

/**
 * Holds rate test data for use in unit tests.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class RateData {
    private final Compounding compounding;
    private final double rate;
    private final double years;
    private final Frequency frequency;
    private final double compoundFactor;
    private final double dCFdR;
    private final double d2CFdR2;
    private final double discountFactor;
    private final double dDFdR;
    private final double d2DFdR2;

    /**
     * Fields constructor for dates data.
     *
     * @param compounding the compounding method.
     * @param rate the annual rate.
     * @param years the number of years of compounding.
     * @param frequency the frequency of the compounding.
     * @param compoundFactor the compound factor for the rate over the number of years.
     * @param dCFdR the first derivative of the compound factor.
     * @param d2cFdR2 the second derivative of the compound factor.
     * @param discountFactor the discount factor for the rate over the number of years.
     * @param dDFdR the first derivative of the discount factor.
     * @param d2dFdR2 the second derivative of the discount factor.
     */
    public RateData(final Compounding compounding, final double rate, final double years, final Frequency frequency,
            final double compoundFactor, final double dCFdR, final double d2cFdR2, final double discountFactor,
            final double dDFdR, final double d2dFdR2) {
        this.compounding = compounding;
        this.rate = rate;
        this.years = years;
        this.frequency = frequency;
        this.compoundFactor = compoundFactor;
        this.dCFdR = dCFdR;
        d2CFdR2 = d2cFdR2;
        this.discountFactor = discountFactor;
        this.dDFdR = dDFdR;
        d2DFdR2 = d2dFdR2;
    }

    /**
     * Gets the compounding method.
     *
     * @return the compounding method.
     */
    public Compounding getCompounding() {
        return compounding;
    }

    /**
     * Gets the annual rate.
     *
     * @return the annual rate.
     */
    public double getRate() {
        return rate;
    }

    /**
     * Gets the number of years of compounding or discounting.
     * @return the number of years.
     */

    public double getYears() {
        return years;
    }

    /**
     * Gets the frequency of compounding.
     *
     * @return the frequency.
     */
    public Frequency getFrequency() {
        return frequency;
    }

    /**
     * Gets the compound factor.
     *
     * @return the compound factor.
     */
    public double getCompoundFactor() {
        return compoundFactor;
    }

    /**
     * Gets the first derivative of the compound factor.
     *
     * @return the first derivative of the compound factor.
     */
    public double getdCFdR() {
        return dCFdR;
    }

    /**
     * Gets the second derivative of the compound factor.
     *
     * @return the second derivative of the compound factor.
     */
    public double getD2CFdR2() {
        return d2CFdR2;
    }

    /**
     * Gets the discount factor.
     *
     * @return the discount factor.
     */
    public double getDiscountFactor() {
        return discountFactor;
    }

    /**
     * Gets the first derivative of the discount factor.
     *
     * @return the first derivative of the discount factor.
     */
    public double getdDFdR() {
        return dDFdR;
    }

    /**
     * Gets the second derivative of the discount factor.
     *
     * @return the second derivative of the discount factor.
     */
    public double getD2DFdR2() {
        return d2DFdR2;
    }

    /**
     * Gets the accrual factor.
     *
     * @return the accrual factor.
     */
    public double getAccrualFactor() {
        return compoundFactor - 1.0;
    }

    /**
     * Gets the first derivative of the accrual factor.
     *
     * @return the first derivative of the accrual factor.
     */
    public double getdAFdR() {
        return getdCFdR();
    }

    /**
     * Gets the second derivative of the accrual factor.
     *
     * @return the second derivative of the accrual factor.
     */
    public double getd2AFdR2() {
        return getD2CFdR2();
    }
}
