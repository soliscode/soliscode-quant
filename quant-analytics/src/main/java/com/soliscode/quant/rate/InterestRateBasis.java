/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCount;

/// This class holds the information required to calculate the future value of money based upon
/// the accrual of interest.
///
/// The components required for the calculation are:
///
/// | Component   | Definition |
/// | :---------- | :--------- |
/// | Day Count   | How to calculate the length of time between two dates. |
/// | Compounding | How to compound the interest. |
/// | Frequency   | How often to compound the interest for periodic compounding. |
///
/// Each market normally has a standard interest rate basis that is used for calculating
/// interest and computing yield. The standard interest rate basis for each market can be found
/// in [InterestRateBases].
///
/// ## The final-period basis
///
/// A basis may hold a second basis for the final coupon period (F-006 design section 3.2): where a convention
/// discounts the final period differently from the others, a cash flow whose final period holds settlement is
/// discounted by it. Under *Standard Securities Calculation Methods* and MSRB Rule G-33(b)(i)(B)(1) it is simple
/// interest at the coupon frequency on the same day count: "(1 + ((E &minus; A)/E &middot; Y/M))". The basis does not
/// know dates; it only holds the final-period basis, and the calculation decides where the final period is. The
/// methods of this class all use the basis's own day count, compounding and frequency, never the final-period basis;
/// [#withFrequency(Frequency)], [#withDayCount(DayCount)] and [#withCompounding(Compounding)] keep it as it is.
///
/// @author evanbergstrom
/// @since 1.0.0
public class InterestRateBasis {

    private final DayCount dayCount;
    private final Frequency frequency;
    private final Compounding compounding;
    private final @Nullable InterestRateBasis finalPeriodBasis;

    /**
     * Fields constructor for interest rate basis objects.
     *
     * @param dayCountArg The day count method for the basis.
     * @param frequencyArg The compounding frequency for the basis.
     * @param compoundingArg The compounding method for the basis.
     * @throws NullPointerException if any of the arguments are null.
     */
    public InterestRateBasis(final DayCount dayCountArg, final Compounding compoundingArg,
        final Frequency frequencyArg) {
        this(dayCountArg, compoundingArg, frequencyArg, null);
    }

    /// Fields constructor for a basis with a basis for the final coupon period.
    ///
    /// @param dayCountArg         The day count method for the basis.
    /// @param compoundingArg      The compounding method for the basis.
    /// @param frequencyArg        The compounding frequency for the basis.
    /// @param finalPeriodBasisArg The basis for the final coupon period, or `null` for none.
    /// @throws NullPointerException if the day count, compounding or frequency is `null`.
    public InterestRateBasis(final DayCount dayCountArg, final Compounding compoundingArg,
            final Frequency frequencyArg, final @Nullable InterestRateBasis finalPeriodBasisArg) {
        this.dayCount = Objects.requireNonNull(dayCountArg, "dayCount");
        this.compounding = Objects.requireNonNull(compoundingArg, "compounding");
        this.frequency = Objects.requireNonNull(frequencyArg, "frequency");
        this.finalPeriodBasis = finalPeriodBasisArg;
    }

    /**
     * Calculates a hash code for the interest rate basis object.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        return Objects.hash(dayCount, frequency, compounding, finalPeriodBasis);
    }

    /**
     * Indicates wether another instance of InterestRateBasis is equal to this one. The two objects are considered
     * equal if they have the same day count, compounding, and frequency values, and the same final-period basis or
     * none.
     *
     * @param obj An object to compare this one to.
     * @return {@code true} if the objects are equal, {@code false} if they are not.
     */
    @Override
    public boolean equals(final @Nullable Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof InterestRateBasis other)) {
            return false;
        }
        return Objects.equals(dayCount, other.dayCount) && frequency == other.frequency
                && Objects.equals(compounding, other.compounding)
                && Objects.equals(finalPeriodBasis, other.finalPeriodBasis);
    }

    /**
     * Converts the InterestRateBasis object to a String. The name will be formatted as a bracketed 3-tuple.
     * <p>
     * Example: {@code InterestRateBasis [dayCount=Actual/Actual, compounding=Periodic, frequency=Semiannual]}
     *
     * @return a string representation of the interest rate basis.
     */
    @Override
    public String toString() {
        return InterestRateBasis.class.getSimpleName() + "[dayCount=" + dayCount + ", compounding=" + compounding
                + ", frequuency=" + frequency
                + (finalPeriodBasis == null ? "" : ", finalPeriodBasis=" + finalPeriodBasis) + "]";
    }


    /// Creates a copy of the basis with a different compounding frequency. The day count and compounding values will
    /// remain the same.
    ///
    /// For example, the basis can be converted to an annual compounding frequency like this:
    /// ```java
    /// InterestRateBasis newBasis = oldBasis.withFrequency(Frequency.ANNUAL);
    ///```
    ///
    /// @param newFrequency The frequency for the newly created basis.
    /// @return The new basis with the specified frequency.
    /// @throws NullPointerException if the {@code newFrequency} argument is null.
    public InterestRateBasis withFrequency(final Frequency newFrequency) {
        return new InterestRateBasis(dayCount, compounding, newFrequency, finalPeriodBasis);
    }

    /// Creates a copy of the basis with a different day count method. The frequency and compounding values will remain
    /// the same.
    ///
    /// For example, the basis can be converted to a ISDA 30/360 day count method like this:
    /// ```java
    ///     InterestRateBasis newBasis = oldBasis.withDayCount(DayCounts.THIRTY_360_ISDA);
    /// ```
    ///
    /// @param newDayCount The day count method for the newly created basis.
    /// @return The new basis with the specified day count method.
    /// @throws NullPointerException if the `newDayCount` argument is null.
    public InterestRateBasis withDayCount(final DayCount newDayCount) {
        return new InterestRateBasis(newDayCount, compounding, frequency, finalPeriodBasis);
    }

    /**
     * Creates a copy of the basis with a different compounding method. The frequency and compounding values will remain
     * the same.
     * <p>
     * For example, the basis can be converted to a simple compounding method like this:
     * ```java
     *      InterestRateBasis newBasis = oldBasis.withDayCount(CompoundingMethod.SIMPLE);
     * ```
     *
     * @param newCompounding The compounding method for the newly created basis.
     * @return The new basis with the specified compounding method.
     * @throws NullPointerException if the {@code newCompounding} argument is null.
     */
    public InterestRateBasis withCompounding(final Compounding newCompounding) {
        return new InterestRateBasis(dayCount, newCompounding, frequency, finalPeriodBasis);
    }

    /// Creates a copy of the basis with a basis for the final coupon period. The day count, compounding and frequency
    /// stay the same.
    ///
    /// For example, the street convention's simple interest over the final period:
    /// ```java
    ///     InterestRateBasis simple = oldBasis.withCompounding(CompoundingMethod.SIMPLE);
    ///     InterestRateBasis newBasis = oldBasis.withFinalPeriodBasis(simple);
    /// ```
    ///
    /// @param newFinalPeriodBasis The basis for the final coupon period.
    /// @return The new basis with the final-period basis.
    /// @throws NullPointerException if the `newFinalPeriodBasis` argument is null.
    public InterestRateBasis withFinalPeriodBasis(final InterestRateBasis newFinalPeriodBasis) {
        return new InterestRateBasis(dayCount, compounding, frequency,
            Objects.requireNonNull(newFinalPeriodBasis, "newFinalPeriodBasis"));
    }

    /// Creates a copy of the basis with no basis for the final coupon period.
    ///
    /// @return The new basis, without a final-period basis.
    public InterestRateBasis withoutFinalPeriodBasis() {
        return new InterestRateBasis(dayCount, compounding, frequency, null);
    }

    /// Returns the basis for the final coupon period, if the basis has one (see the class description).
    ///
    /// @return the final-period basis, or empty
    public Optional<InterestRateBasis> getFinalPeriodBasis() {
        return Optional.ofNullable(finalPeriodBasis);
    }

    /**
     * Returns the day count conventions used to calculate time in years.
     *
     * @return the dayCount
     * @see DayCount
     */
    public DayCount getDayCount() {
        return dayCount;
    }

    /**
     * Returns the compounding frequency used to calculate the yield for instruments that use periodic compounding.
     *
     * @return The compounding frequency
     * @see Frequency
     */
    public Frequency getFrequency() {
        return frequency;
    }

    /**
     * Returns the compounding method used to calculate the yield.
     *
     * @return The compounding method
     * @see Compounding
     */
    public Compounding getCompounding() {
        return compounding;
    }

    /**
     * Returns a factor that can be used to find the future value (<i>i.e.</i> the sum of the principal amount and the
     * interest accumulated at a future time), based upon the compounding formula and the compounding frequency.
     * <p>
     * The future value of an amount of money one year in the future based upon a 5% interest rate can be found like
     * this:
     * ```java
     *      double currentValue = 100.0;
     *      double futureValue = currentValue * basis.compoundFactor(0.05, 1.0);
     * ```
     * If the value at a specific date in the future is needed, use
     * {@link InterestRateBasis#compoundFactor(double,LocalDate,LocalDate)}
     *
     * @param annualRate The annual interest rate at which interest is accruing.
     * @param years      The number of years the interest accrues over.
     * @return The compound factor used to calculate the future value.
     */
    public double compoundFactor(final double annualRate, final double years) {
        return compounding.compoundFactor(annualRate, years, frequency);
    }

    /**
     * Returns a factor that can be used to find the value at a future date (<i>i.e.</i> the sum of the principal amount
     * and the interest accumulated at a future time) of a principal amount at the current date, based upon the
     * compounding formula and the compounding frequency.
     * <p>
     * The future value of a amount of money at a date in the future based upon a 5% interest rate can be found like
     * this:
     * ```java
     *      double currentValue = 100.0;
     *      LocalDate currentDate = LocalDate.of(2023, 1, 1);
     *      LocalDate futureDate = LocalDate.of(2024, 3, 1);
     *      double futureValue = currentValue * basis.compoundFactor(0.05, currentDate, futureDate);
     * ```
     *
     * @param annualRate  The annual interest rate at which interest is accruing.
     * @param currentDate The date the value will start to accrue.
     * @param futureDate  The date for which the compound factor will be calculated.
     * @return The compound factor used to calculate the future value.
     * @throws NullPointerException if the {@code currentDate} or {@code futureDate} are null.
     */
    public double compoundFactor(final double annualRate, final LocalDate currentDate, final LocalDate futureDate) {
        return compoundFactor(annualRate, dayCount.yearFraction(currentDate, futureDate));
    }

    /**
     * Returns a factor that can be used to find the future value (<i>i.e.</i> the sum of the principal amount and the
     * interest accumulated at a future time). This version of the function returns the compound factor and the first n
     * derivatives of future value with respect to the annual rate, depending on the order of annualRate parameter.
     *
     * @param <N>        The numeric type  for the annual rate and the result.
     * @param annualRate The annual interest rate at which interest is accruing. The order of this parameter will
     *                   determine the order of the return value.
     * @param years      The number of years the interest accrues over.
     * @return The future value and the first n derivatives with respect to the annual rate.
     */
    public final <N> N compoundFactor(final N annualRate, final double years) {
        return compounding.compoundFactor(annualRate, years, frequency);
    }

    /**
     * Returns a factor that can be used to find the future value (<i>i.e.</i> the sum of the principal amount and the
     * interest accumulated at a future time). This version of the function returns the compound factor and the first n
     * derivatives of future value with respect to the annual rate, depending on the order of annualRate parameter.
     *
     * @param <N>        The numeric type  for the annual rate and the result.
     * @param annualRate The annual interest rate at which interest is accruing. The order of this parameter will
     *                   determine the order of the return value.
     * @param currentDate the current date.
     * @param futureDate the future date to find the compound factor for.
     * @return The future value and the first n derivatives with respect to the annual rate.
     */
    public final <N> N compoundFactor(final N annualRate, final LocalDate currentDate, final LocalDate futureDate) {
        return compoundFactor(annualRate, dayCount.yearFraction(currentDate, futureDate));
    }

    /**
     * Returns a factor that can be used to find the interest that has accumulated at a future time).
     *
     * @param annualRate The annual interest rate at which interest is accruing.
     * @param years      The number of years the interest accrues over.
     * @return The interest that has accrued.
     */
    public double accrualFactor(final double annualRate, final double years) {
        return compounding.accrualFactor(annualRate, years, frequency);
    }

    /**
     * Returns a factor that can be used to find the interest that has accumulated at a future time).
     *
     * @param annualRate The annual interest rate at which interest is accruing.
     * @param currentDate the current date.
     * @param futureDate the future date to find the accrual factor for.
     * @return The interest that has accrued.
     */
    public double accrualFactor(final double annualRate, final LocalDate currentDate, final LocalDate futureDate) {
        return accrualFactor(annualRate, dayCount.yearFraction(currentDate, futureDate));
    }

    /**
     * Returns a factor that can be used to find the interest that has accumulated at a future time). This version of
     * the function returns the accrual factor and the first n derivatives of future value with respect to the annual
     * rate, depending on the order of annualRate parameter.
     *
     * @param <N>        The numeric type  for the annual rate and the result.
     * @param annualRate The annual interest rate at which interest is accruing. The order of this parameter will
     *                   determine the order of the return value.
     * @param years      The number of years the interest accrues over.
     * @return The accrual value and the first n derivatives with respect to the annual rate.
     */
    public final <N> N accrualFactor(final N annualRate, final double years) {
        return compounding.accrualFactor(annualRate, years, frequency);
    }

    /**
     * Returns a factor that can be used to find the interest that has accumulated at a future time). This version of
     * the function returns the accrual factor and the first n derivatives of future value with respect to the annual
     * rate, depending on the order of annualRate parameter.
     *
      * @param <N>        The numeric type  for the annual rate and the result.
    * @param annualRate The annual interest rate at which interest is accruing. The order of this parameter will
     *                   determine the order of the return value.
     * @param currentDate the current date.
     * @param futureDate the future date to find the accrual factor for.
     * @return The accrual value and the first n derivatives with respect to the annual rate.
     */
    public final <N> N accrualFactor(final N annualRate, final LocalDate currentDate,
            final LocalDate futureDate) {
        return accrualFactor(annualRate, dayCount.yearFraction(currentDate, futureDate));
    }

    /**
     * Returns a factor that can be used to calculates the present worth of future cash flows. This is the current
     * principal amount that would be need to accrue interest such that the sum of the principal and interest would
     * equal the future amount. It is the inverse of the compounding factor.
     *
     * @param annualRate The annual interest rate at which interest is accruing.
     * @param years      The number of years in the future that interest accrues over.
     * @return The present value (<i>i.e.</i> The current value of the future amount.
     */
    public final double discountFactor(final double annualRate, final double years) {
        return compounding.discountFactor(annualRate, years, frequency);
    }

    /**
     * Returns a factor that can be used to calculates the present worth of future cash flows. This is the current
     * principal amount that would be need to accrue interest such that the sum of the principal and interest would
     * equal the future amount. It is the inverse of the compounding factor.
     *
     * @param annualRate The annual interest rate at which interest is accruing.
     * @param currentDate the current date.
     * @param futureDate the future date to find the discount factor for.
     * @return The present value (<i>i.e.</i> The current value of the future amount.
     */
    public final double discountFactor(final double annualRate, final LocalDate currentDate,
            final LocalDate futureDate) {
        return discountFactor(annualRate, dayCount.yearFraction(currentDate, futureDate));
    }

    /**
     * Returns a factor that can be used to calculates the present value of future cash flows. This is the current
     * principal amount that would be need to accrue interest such that the sum of the principal and interest would
     * equal the future amount. It is the inverse of the compounding factor. This version of the function returns the
     * discount factor and the first n derivatives of future value with respect to the annual rate, depending on the
     * order of annualRate parameter.
     *
     * @param <N>        The numeric type  for the annual rate and the result.
     * @param annualRate The annual interest rate at which interest is accruing. The order of this parameter will
     *                   determine the order of the return value.
     * @param years      The number of years in the future that interest accrues over.
     * @return The present value and the first n derivatives with respect to the annual rate.
     */
    public final <N> N discountFactor(final N annualRate, final double years) {
        return compounding.discountFactor(annualRate, years, frequency);
    }

    /**
     * Returns a factor that can be used to calculates the present value of future cash flows. This is the current
     * principal amount that would be need to accrue interest such that the sum of the principal and interest would
     * equal the future amount. It is the inverse of the compounding factor. This version of the function returns the
     * discount factor and the first n derivatives of future value with respect to the annual rate, depending on the
     * order of annualRate parameter.
     *
     * @param <N>        The numeric type  for the annual rate and the result.
     * @param annualRate The annual interest rate at which interest is accruing. The order of this parameter will
     *                   determine the order of the return value.
     * @param currentDate the current date.
     * @param futureDate the future date to find the discount factor for.
     * @return The present value and the first n derivatives with respect to the annual rate.
     */
    public final <N> N discountFactor(final N annualRate, final LocalDate currentDate, final LocalDate futureDate) {
        return discountFactor(annualRate, dayCount.yearFraction(currentDate, futureDate));
    }

    /**
     * Returns the rate that would be needed over the specified period and frequency to arrive at a compounding factor.
     * It is used to figure out the rate implied by a current valuation of future cashflows. It is the reflexive form of
     * the compounding formula.
     *
     * @param compoundFactor The compounding factor to calculate the rate for.
     * @param years          The number of years between the current and future cashflow.
     *                       formulae.
     * @return The rate that is implied by the compounding factor.
     */
    public final double impliedRate(final double compoundFactor, final double years) {
        return compounding.impliedRate(compoundFactor, years, frequency);
    }

    /**
     * Whether a rate is in this basis's domain over a time: whether every discount factor at the rate, over any
     * time from zero up to {@code years}, is finite and positive ({@link Compounding#allowsRate}).
     *
     * @param annualRate The annual rate.
     * @param years      The longest time the rate applies over, in years.
     * @return {@code true} if every discount factor at the rate up to {@code years} is finite and positive.
     */
    public final boolean allowsRate(final double annualRate, final double years) {
        return compounding.allowsRate(annualRate, years, frequency);
    }

    /**
     * Returns the rate that would be needed over the specified period and frequency to arrive at a compounding factor.
     * It is used to figure out the rate implied by a current valuation of future cashflows. It is the reflexive form of
     * the compounding formula.
     *
     * @param compoundFactor The compounding factor to calculate the rate for.
     * @param currentDate the current date.
     * @param futureDate the future date to find the implied rate for.
     * @return The rate that is implied by the compounding factor.
     */
    public final double impliedRate(final double compoundFactor, final LocalDate currentDate,
            final LocalDate futureDate) {
        return compounding.impliedRate(compoundFactor, dayCount.yearFraction(currentDate, futureDate), frequency);
    }

    /**
     * Compute the implied forward rate between two dates given the rates at those dates.
     *
     * @param startRate the starting rate.
     * @param startTimeYears the starting time in years.
     * @param endRate the ending rate.
     * @param endTimeYears the ending time in years.
     * @return the implied forward rate.
     */
    public final double forwardRate(final double startRate, final double startTimeYears, final double endRate,
            final double endTimeYears) {
        double forwardFactor = compounding.compoundFactor(endRate, endTimeYears, frequency)
                / compounding.compoundFactor(startRate, startTimeYears, frequency);
        double forwardYears = endTimeYears - startTimeYears;
        return impliedRate(forwardFactor, forwardYears);
    }

    /**
     * Compute the implied forward rate between two dates given the rates at those dates.
     *
     * @param refDate the reference date.
     * @param startRate the starting rate.
     * @param startDate the starting date.
     * @param endRate the ending rate
     * @param endDate the ending date
     * @return the implied forward rate.
     */
    public final double forwardRate(final LocalDate refDate, final double startRate, final LocalDate startDate,
            final double endRate, final LocalDate endDate) {
        double startTimeYears = dayCount.yearFraction(refDate, startDate);
        double endTimeYears = dayCount.yearFraction(refDate, endDate);
        return forwardRate(startRate, startTimeYears, endRate, endTimeYears);
    }

    /**
     * Converts a rate with this interest rate basis to the equivalent rate for a different basis.
     *
     * @param rate the rate to convert.
     * @param years the time over which the rate will be applied.
     * @param otherBasis the interest rate basis to convert to.
     * @return the rate for the new basis.
     */
    public final double convertRateToBasis(final double rate, final double years, final InterestRateBasis otherBasis) {
        double compoundFactor = compoundFactor(rate, years);
        double otherAnnualRate = impliedRate(compoundFactor, years);
        return otherAnnualRate;
    }
}
