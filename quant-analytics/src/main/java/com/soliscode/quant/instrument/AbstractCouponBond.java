/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * The implementation base class for instruments that model coupon paying bonds. Subclasses of CouponBond
 * will generally implement one of two interfaces, depending on the type of coupon they pay:
 * <ul>
 *   <li>{@link FixedRateBond}</li>
 *   <li>{@link FloatingRateBond}</li>
 * </ul>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractCouponBond extends AbstractBond implements CouponBond {

    private final DateAdjustment dateAdjustment;
    private final RollConvention rollConvention;
    private final Optional<LocalDate> firstRegularDate;
    private final Optional<LocalDate> lastRegularDate;

    /**
     * The fields constructor for {@code AbstractBond}. This will be called by subclasses of AbstractBond.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance.
     * @param maturityDate          Date the bond matures and the final principal payment is made.
     * @param calendar              Calendar used to define the business days for the market.
     * @param yieldBasis            Basis used for computing the yield.
     * @param originalNotional      The original notional amount for the bond.
     * @param offeringYield         Yield of the bond based upon it's offering price.
     * @param offeringPrice         Price at offering.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @param dateAdjustmentArg     The date adjustment methodology used to move settlement to a business day.
     * @param rollConventionArg     The convention used to determine coupon dates that occur at the end of the month.
     * @param firstRegularDateArg   The first regular coupon date after an irregular first period.
     * @param lastRegularDateArg    The last regular coupon date before an irregular last period.
     */
    protected AbstractCouponBond(final BondMarket market, final LocalDate firstSettleDate, final LocalDate maturityDate,
                final Calendar calendar, final InterestRateBasis yieldBasis, final double originalNotional,
                final DateAdjustment dateAdjustmentArg, final RollConvention rollConventionArg,
                final Optional<LocalDate> firstRegularDateArg, final Optional<LocalDate> lastRegularDateArg,
                final double offeringYield, final double offeringPrice, final PriceConvention priceConvention) {
        super(market, firstSettleDate, maturityDate, calendar, yieldBasis, originalNotional,
                offeringYield, offeringPrice, priceConvention);
        this.dateAdjustment = dateAdjustmentArg;
        this.rollConvention = rollConventionArg;
        this.firstRegularDate = firstRegularDateArg;
        this.lastRegularDate = lastRegularDateArg;
    }

    /**
     * Copy constructor. All subclasses are immutable, so this constructor will be sued to create copies
     * of objects with certain fields overridden.
     *
     * @param other An instance to copy.
     */
    protected AbstractCouponBond(final AbstractCouponBond other) {
        super(other);
        this.dateAdjustment = other.dateAdjustment;
        this.rollConvention = other.rollConvention;
        this.firstRegularDate = other.firstRegularDate;
        this.lastRegularDate = other.lastRegularDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DateAdjustment getDateAdjustment() {
        return dateAdjustment;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RollConvention getRollConvention() {
        return rollConvention;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<LocalDate> getFirstRegularDate() {
        return firstRegularDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<LocalDate> getLastRegularDate() {
        return lastRegularDate;
    }

    /**
     * This is the base class for builders of objects of subclasses of {@code CouponBond}. All builders for
     * subclasses should extend this builder class.
     *
     * @param <B> The builder class of the bond class that will be instantiated.
     * @param <I> The bond class that will be instantiated.
     */
    public abstract static class Builder<B extends CouponBond.Builder<B, I>, I extends CouponBond>
            extends AbstractBond.Builder<B, I> implements CouponBond.Builder<B, I> {

        private Optional<DayCount> couponDayCountOption = Optional.empty();
        private Optional<Compounding> couponCompoundingOption = Optional.empty();
        private Optional<Frequency> couponFrequencyOption = Optional.empty();
        private Optional<DateAdjustment> dateAdjustmentOption = Optional.empty();
        private Optional<RollConvention> rollConventionOption = Optional.empty();
        private Optional<LocalDate> firstRegularDateOption = Optional.empty();
        private Optional<LocalDate> lastRegularDateOption = Optional.empty();
        private boolean couponDayCountGiven;

        /**
         * Create a builder with no field values set. Some mandatory fields must be set in order
         * to successfully build a bond, depending on the type of bond builder.
         */
        protected Builder() {
        }

        /**
         * Construct a builder from another builder. All the fields that were set on the first
         * builder will be set in the new builder.
         *
         * @param other A builder to copy the state of.
         */
        protected Builder(final Builder<B, I> other) {
            super(other);
            this.couponDayCountOption = other.couponDayCountOption;
            this.couponCompoundingOption = other.couponCompoundingOption;
            this.couponFrequencyOption = other.couponFrequencyOption;
            this.dateAdjustmentOption = other.dateAdjustmentOption;
            this.rollConventionOption = other.rollConventionOption;
            this.firstRegularDateOption = other.firstRegularDateOption;
            this.lastRegularDateOption = other.lastRegularDateOption;
            this.couponDayCountGiven = other.couponDayCountGiven;
        }

        /**
         * Create a builder initialized with the field values of the bond passed as an argument. Since
         * bond objects are immutable, there is no point in using a copy constructor. This should be used
         * where a copy of a bond is needed with some modifications.
         *
         * @param other The bond to copy the field values from.
         */
        protected Builder(final CouponBond other) {
            super(other);
            this.couponDayCountOption = Optional.of(other.getCouponBasis().getDayCount());
            this.couponCompoundingOption = Optional.of(other.getCouponBasis().getCompounding());
            this.couponFrequencyOption = Optional.of(other.getCouponBasis().getFrequency());
            this.dateAdjustmentOption = Optional.of(other.getDateAdjustment());
            this.rollConventionOption = Optional.of(other.getRollConvention());
            this.firstRegularDateOption = other.getFirstRegularDate();
            this.lastRegularDateOption = other.getLastRegularDate();
            this.couponDayCountGiven = true;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setCouponRateBasis(final InterestRateBasis couponRateBasis) {
            this.couponDayCountOption = Optional.of(couponRateBasis.getDayCount());
            this.couponCompoundingOption = Optional.of(couponRateBasis.getCompounding());
            this.couponFrequencyOption = Optional.of(couponRateBasis.getFrequency());
            this.couponDayCountGiven = true;
            return self();
        }

        /**
         * Sets the coupon rate basis to a market's default, so that {@link #isCouponDayCountGiven()} is {@code false}:
         * a bond paying on month ends then takes its market's month-end day count in place of the coupon day count
         * for its coupon periods (F-006 design section 3.1).
         *
         * @param couponRateBasis the market's default coupon rate basis.
         */
        protected final void setCouponRateBasisFromMarket(final InterestRateBasis couponRateBasis) {
            this.couponDayCountOption = Optional.of(couponRateBasis.getDayCount());
            this.couponCompoundingOption = Optional.of(couponRateBasis.getCompounding());
            this.couponFrequencyOption = Optional.of(couponRateBasis.getFrequency());
            this.couponDayCountGiven = false;
        }

        /**
         * Whether the caller set the coupon day count since the market's defaults were set. A caller's coupon day
         * count is the inner day count of the bond's coupon periods; only the market's may give way to its month-end
         * day count (F-006 design sections 3.1 and 4).
         *
         * @return {@code true} if the caller set the coupon day count.
         */
        public boolean isCouponDayCountGiven() {
            return couponDayCountGiven;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setCouponDayCount(final DayCount dayCount) {
            this.couponDayCountOption = Optional.of(dayCount);
            this.couponDayCountGiven = true;
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<DayCount> getCouponDayCount() {
            return couponDayCountOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setCouponCompounding(final Compounding compounding) {
            this.couponCompoundingOption = Optional.of(compounding);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Compounding> getCouponCompounding() {
            return couponCompoundingOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setCouponFrequency(final Frequency frequency) {
            this.couponFrequencyOption = Optional.of(frequency);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Frequency> getCouponFrequency() {
            return couponFrequencyOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setBasis(final InterestRateBasis basis) {
            setCouponRateBasis(basis);
            setYieldBasis(basis);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setDateAdjustment(final DateAdjustment dateAdjustment) {
            this.dateAdjustmentOption = Optional.of(dateAdjustment);
            return self();
        }

        /**
         * Get the date adjustment methodology if it has been set in to the builder.
         *
         * @return the date adjustment methodology
         * @see DateAdjustment
         */
        public Optional<DateAdjustment> getDateAdjustment() {
            return dateAdjustmentOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setRollConvention(final RollConvention rollConvention) {
            this.rollConventionOption = Optional.of(rollConvention);
            return self();
        }

        /**
         * Get the roll convention for the bond if it has been set in to the builder.
         *
         * @return the roll convention.
         */
        public Optional<RollConvention> getRollConvention() {
            return rollConventionOption;
        }

        /**
         * Set the first regular coupon date for the bond. This is for bonds that
         * have an irregular first coupon period.
         *
         * @param  firstRegularDate The first regular coupon date.
         * @return An instance of the builder.
         */
        @Override
        public final B setFirstRegularDate(final LocalDate firstRegularDate) {
            this.firstRegularDateOption = Optional.of(firstRegularDate);
            return self();
        }

        /**
         * Gets the first regular coupon date for the bond if it has been set in to the builder.
         *
         * @return the first regular coupon date.
         */
        public Optional<LocalDate> getFirstRegularDate() {
            return firstRegularDateOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setLastRegularDate(final LocalDate lastRegularDate) {
            this.lastRegularDateOption = Optional.of(lastRegularDate);
            return self();
        }

        /**
         * Gets the last regular coupon date for the bond if it has been set in to the builder.
         *
         * @return the last regular coupon date.
         */
        public Optional<LocalDate> getLastRegularDate() {
            return lastRegularDateOption;
        }

        /**
         * {@inheritDoc}
         * <p>
         * The bond takes the market's default date adjustment, roll convention and coupon rate basis. It resets the
         * roll convention: one set before it, or copied from a bond, is replaced by the market's default. Set the roll
         * convention after {@code setMarket} (the user's decision, #44; F-006 design 10.6).
         */
        @Override
        public B setMarket(final BondMarket market) {
            super.setMarket(market);
            setDateAdjustment(market.getDefaultDateAdjustment());
            setRollConvention(market.getDefaultRollConvention());
            setCouponRateBasisFromMarket(market.getDefaultCouponRateBasis());
            return self();
        }
    }
}
