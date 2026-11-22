/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * Interface for all coupon-paying bonds.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface CouponBond extends Bond {

    /**
     * Gets the interest rate basis for calculating the interest payments.
     * @return the interest rate basis for calculating the coupon.
     */
    InterestRateBasis getCouponBasis();

    /**
     * Gets the date adjustment methodology for the bond. The adjustment will be one of the values in the
     * {@link DateAdjustments} class.
     *
     * @return the date adjustment methodology.
     * @see DateAdjustment
     */
    DateAdjustment getDateAdjustment();

    /**
     * Gets the roll convention used for the bond. The roll convention will be one of the values in the
     * {@link RollConvention} class.
     *
     * @return the roll convention.
     * @see RollConvention
     */
    RollConvention getRollConvention();

    /**
     * Gets the first regular coupon date for the bond if on has been set. There will be a first regular coupon
     * date value if the bond has an irregular first coupon period.
     *
     * @return the first regular coupon date.
     */
    Optional<LocalDate> getFirstRegularDate();

    /**
     * Gets the last regular coupon date for the bond if on has been set. There will be a last regular coupon
     * date value if the bond has an irregular last coupon period.
     *
     * @return the last regular coupon date.
     */
    Optional<LocalDate> getLastRegularDate();

    /**
     * Interface for builders of objects of subclasses of {@code CouponBond}. All builders for
     * subclasses should implement this builder interface.
     *
     * @param <B> The builder class of the bond class that will be instantiated.
     * @param <I> The bond class that will be instantiated.
     */
    interface Builder<B extends CouponBond.Builder<B, I>, I extends CouponBond> extends Bond.Builder<B, I> {

        /**
         * Set the interest date basis used to calculate coupon interest payments into the builder.
         * @param couponRateBasis The interest rate basis used to calculate the coupon interest payments.
         * @return An instance of the builder.
         */
        B setCouponRateBasis(InterestRateBasis couponRateBasis);

        /**
         * Set the day count convention used to calculate coupon interest payments into the builder.
         *
         * @param dayCount The day count convention used to calculate the coupon interest payments.
         * @return An instance of the builder.
         */
        B setCouponDayCount(DayCount dayCount);

        /**
         * Get the day count methodology used for computing the coupon if it has been set in to the builder.
         *
         * @return an {@code Optional} containing the day count methodology if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         * @see DayCount
         */
        Optional<DayCount> getCouponDayCount();

        /**
         * Set the compounding convention used to calculate coupon interest payments into the builder.
         * @param compounding The compounding convention used to calculate the coupon interest payments.
         * @return An instance of the builder.
         */
        B setCouponCompounding(Compounding compounding);

        /**
         * Gets the coupon interest compounding method if it has been set into the builder.
         *
         * @return an {@code Optional} containing the coupon interest compounding if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         */
        Optional<Compounding> getCouponCompounding();

        /**
         * Set the frequency of coupon payments.
         *
         * @param frequency the frequency of coupon payments.
         * @return An instance of the builder.
         */
        B setCouponFrequency(Frequency frequency);

        /**
         * Gets the coupon payment frequency if it has been set into the builder.
         *
         * @return an {@code Optional} containing the coupon payment Frequency if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         */
        Optional<Frequency> getCouponFrequency();

        /**
         * Set the interest date basis used to calculate coupon interest payments and the yield into the builder.
         * This is a convenience method for the majority of bonds that have the same interest rate basis for both
         * the coupon payments and the yield calculation. Calling this method:
         * ```java
         *      builder.setBasis(InterestRateBases.US_TREASURY_BOND)
         * ```
         * is equivalent to setting the coupon basis and yield basis separately:
         * ```java
         *      builder
         *          .setCouponRateBasis(InterestRateBases.US_TREASURY_BOND)
         *          .setYieldBasis(InterestRateBases.US_TREASURY_BOND)
         * ```
         * A fixed coupon follows its coupon rate basis's compounding (F-006 design section 10.1), so that call gives a
         * Treasury bond a {@code PERIODIC} coupon basis, not its market's {@code SIMPLE} one
         * ({@code InterestRateBases.US_TREASURY_COUPON}): a regular coupon still pays R/2, but a short first coupon
         * of fraction f pays (1 + R/2)<sup>2f</sup> &minus; 1. To keep simple coupons and quote the yield on another
         * basis, set the yield basis alone ({@code setYieldBasis}).
         * @param couponRateBasis The interest rate basis used to calculate the coupon interest payments.
         * @return An instance of the builder.
         */
        B setBasis(InterestRateBasis couponRateBasis);

        /**
         * Sets the methodology used to move periodic payment dates to business dates into the builder.
         * The possible values for the date adjustment can be found in the
         * {@link DateAdjustments} class.
         *
         * @param dateAdjustment The date adjustment methodology.
         * @return The business date for the payment.
         * @see DateAdjustments
         */
        B setDateAdjustment(DateAdjustment dateAdjustment);

        /**
         * Sets the roll convention used to adjust end of month dates int other builder. The possible values for
         * the roll convention can be found in the {@link RollConventions}
         * class.
         *
         * @param rollConvention The roll convention to set for the bond.
         * @return An instance of the builder.
         * @see RollConvention
         */
        B setRollConvention(RollConvention rollConvention);

        /**
         * Set the first regular coupon date for the bond. This is for bonds that
         * have an irregular first coupon period.
         *
         * @param  firstRegularDate The first regular coupon date.
         * @return An instance of the builder.
         */
        B setFirstRegularDate(LocalDate firstRegularDate);

        /**
         * Set the last regular coupon date for the bond. This is for bonds that
         * have an irregular last coupon period.
         *
         * @param  lastRegularDate The last regular coupon date.
         * @return An instance of the builder.
         */
        B setLastRegularDate(LocalDate lastRegularDate);
    }
}
