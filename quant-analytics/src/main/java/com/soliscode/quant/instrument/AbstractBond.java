/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.pricing.Priceable;
import com.soliscode.quant.pricing.PricingTerms;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * The implementation base class for instrument classes that implement the {@link Bond} interface.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractBond extends AbstractInstrument<BondMarket> implements Bond, Priceable {

    private final LocalDate firstSettleDate;
    private final LocalDate maturityDate;
    private final InterestRateBasis yieldBasis;
    private final double originalNotional;
    private final double offeringYield;
    private final double offeringPrice;
    private final PriceConvention priceConvention;

    /**
     * The fields constructor for {@code AbstractBond}. This will be called by subclasses of AbstractBond.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDateArg    Date the bond can settle after issuance.
     * @param maturityDateArg       Date the bond matures and the final principal payment is made.
     * @param calendar              Calendar used to define the business days for the market.
     * @param yieldBasisArg         Basis used for computing the yield.
     * @param originalNotionalArg   The original notional amount for the bond.
     * @param offeringYieldArg      Yield of the bond based upon it's offering price.
     * @param offeringPriceArg      Price at offering.
     * @param priceConventionArg    The convention used to quote the price of the bond.
     */
    protected AbstractBond(final BondMarket market, final LocalDate firstSettleDateArg, final LocalDate maturityDateArg,
                final Calendar calendar, final InterestRateBasis yieldBasisArg,
                final double originalNotionalArg, final double offeringYieldArg, final double offeringPriceArg,
                final PriceConvention priceConventionArg) {
        super(market, calendar);
        this.firstSettleDate = firstSettleDateArg;
        this.maturityDate = maturityDateArg;
        this.yieldBasis = yieldBasisArg;
        this.originalNotional = originalNotionalArg;
        this.offeringYield = offeringYieldArg;
        this.offeringPrice = offeringPriceArg;
        this.priceConvention = priceConventionArg;
    }

    /**
     * Copy constructor. All subclasses are immutable, so this constructor will be sued to create copies
     * of objects with certain fields overridden.
     * @param other An instance to copy.
     */
    protected AbstractBond(final AbstractBond other) {
        super(other);
        this.firstSettleDate = other.firstSettleDate;
        this.maturityDate = other.maturityDate;
        this.yieldBasis = other.yieldBasis;
        this.originalNotional = other.originalNotional;
        this.offeringYield = other.offeringYield;
        this.offeringPrice = other.offeringPrice;
        this.priceConvention = other.priceConvention;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: the bond's conventions (its analytics are Bond's facade, F-001 design section 22.2)
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate settleDate(final LocalDate tradeDate) {
        return settleDate(tradeDate, firstSettleDate, getCalendar(), getMarket().getDefaultSettleDelay());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double notional(final LocalDate settleDate, final Scenario scenario) {
        return CashflowCalculations.remainingNotional(getCashflows(), settleDate, scenario);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double maturityInYears(final LocalDate settleDate) {
        return yieldBasis.getDayCount().yearFraction(settleDate, maturityDate);
      }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasOptions() {
        return !getOptions().isEmpty();
    }

    /**
     * The date a payment scheduled on a date is paid on: the date adjusted by the date adjustment on the bond's
     * payment calendar, which is its calendar, or its market's payment calendar
     * ({@link BondMarket#getDefaultPaymentCalendar()}) when its calendar is the market's default calendar, as a
     * fixed-coupon bond's payments are (31 CFR 356.30(a); F-006 design section 11.1).
     *
     * @param market         The bond's market.
     * @param calendar       The bond's calendar.
     * @param dateAdjustment The bond's date adjustment.
     * @param scheduledDate  The date the payment is scheduled for.
     * @return the payment date.
     * @throws NullPointerException if an argument is {@code null}.
     */
    protected static LocalDate paymentDate(final BondMarket market, final Calendar calendar,
            final DateAdjustment dateAdjustment, final LocalDate scheduledDate) {
        Objects.requireNonNull(market, "market");
        Objects.requireNonNull(calendar, "calendar");
        Objects.requireNonNull(dateAdjustment, "dateAdjustment");
        Objects.requireNonNull(scheduledDate, "scheduledDate");
        final Calendar paymentCalendar = calendar.equals(market.getDefaultCalendar())
                ? market.getDefaultPaymentCalendar() : calendar;
        return dateAdjustment.adjust(scheduledDate, paymentCalendar);
    }

    /**
     * The terms the pricing engine prices the bond by (F-001 requirements R-03, design section 14.1): its cash flows,
     * options, option convention, yield basis, price convention, market convention, discount-to function and accrued
     * interest ({@link #accruedInterest(LocalDate, Scenario)}, so a subclass's own convention is kept), with its times
     * measured in coupon periods.
     *
     * @return the terms.
     */
    @Override
    public PricingTerms getPricingTerms() {
        return pricingTermsBuilder().build();
    }

    /**
     * A builder of the bond's terms, with what {@link #getPricingTerms()} sets, for a subclass to complete: a zero's
     * time measure, say.
     *
     * @return a builder of the bond's terms.
     */
    protected final PricingTerms.Builder pricingTermsBuilder() {
        return PricingTerms.builder(getCashflows(), getMarket().getMarketConvention(), getPriceConvention())
                .setOptions(getOptions())
                .setDefaultOptionConvention(getOptionConvention())
                .setYieldBasis(getYieldBasis())
                .setDiscountTo(discountTo())
                .setAccruedInterest(this::accruedInterest);
    }

    /**
     * The date each cash flow is discounted to, as the market convention says (F-006 requirements D-7): its
     * scheduled date or its payment date.
     *
     * @return the function giving the date discounted to.
     */
    protected final Function<Cashflow, LocalDate> discountTo() {
        return getMarket().getMarketConvention().getDiscountTo() == MarketConvention.DiscountTo.SCHEDULED_DATE
            ? Cashflow::getScheduledDate : Cashflow::getDate;
    }

    /**
     * An option with its market's days of notice after trade (F-006 requirements D-6), given to it when the bond is
     * built: an option whose style has none given takes the market's, still not given, so it takes another market's
     * when reused there; one whose style the caller gave some, zero included, keeps them, as the caller's setting
     * (requirements R-21, design 10.5).
     *
     * @param option the option.
     * @param noticeAfterTradeDays the market convention's days of notice after trade.
     * @return the option with the days of notice after trade.
     */
    protected static EmbeddedOption withMarketNoticeAfterTrade(final EmbeddedOption option,
            final int noticeAfterTradeDays) {
        return option.getExerciseStyle().isNoticeAfterTradeDaysGiven()
            ? option : option.withMarketNoticeAfterTradeDays(noticeAfterTradeDays);
    }

    private static LocalDate settleDate(final LocalDate tradeDate, final LocalDate firstSettleDate,
            final Calendar holidayCalendar, final int settleDateOffset) {

        LocalDate settleDate = holidayCalendar.plusBusinessDays(tradeDate, settleDateOffset);
        if (tradeDate.isBefore(firstSettleDate)) {
            settleDate = firstSettleDate;
        }
        return settleDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getFirstSettleDate() {
        return firstSettleDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public InterestRateBasis getYieldBasis() {
        return yieldBasis;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PriceConvention getPriceConvention() {
        return priceConvention;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getOriginalNotional() {
        return originalNotional;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getOfferingPrice() {
        return offeringPrice;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getOfferingYield() {
        return offeringYield;
    }

    /**
     * This is the base class for Builder classes for subclasses of {@code AbstractBond}. It handles
     * copy semantics and setter methods for the fields of {@code Bond}.
     *
     * @param <B> The most derived builder class that instances will be created of.
     * @param <I> The instrument class that is created by this builder.
     * @see com.soliscode.common.core.builder.Builder
     */
    public abstract static class Builder<B extends Bond.Builder<B, I>, I extends Bond>
            extends AbstractInstrument.Builder<B, BondMarket, I> implements Bond.Builder<B, I> {

        /** The original notional value to use for the bond when it is not set in the builder. */
        protected static final double DEFAULT_ORIGINAL_NOTIONAL = 100.0;

        private Optional<LocalDate> firstSettleDateOption;
        private Optional<LocalDate> maturityDateOption;
        private Optional<Double> originalNotionalOption;
        private Optional<Double> offeringYieldOption;
        private Optional<Double> offeringPriceOption;
        private Optional<DayCount> yieldDayCountOption;
        private Optional<Frequency> yieldFrequencyOption;
        private Optional<Compounding> yieldCompoundingOption;
        private Optional<PriceConvention> priceConventionOption;
        private Optional<InterestRateBasis> yieldFinalPeriodBasisOption = Optional.empty();
        private boolean yieldBasisGiven;

        /**
         * Create a builder with no field values set. Some mandatory fields must be set in order
         * to successfully build a bond, depending on the type of bond builder.
         */
        protected Builder() {
            super();
            this.firstSettleDateOption = Optional.empty();
            this.maturityDateOption = Optional.empty();
            this.originalNotionalOption = Optional.empty();
            this.offeringYieldOption = Optional.empty();
            this.offeringPriceOption = Optional.empty();
            this.yieldDayCountOption = Optional.empty();
            this.yieldFrequencyOption = Optional.empty();
            this.yieldCompoundingOption = Optional.empty();
            this.priceConventionOption = Optional.empty();
        }

        /**
         * Construct a builder from another builder. All the fields that were set on the first
         * builder will be set in the new builder.
         * @param other A builder to copy the state of.
         */
        protected Builder(final Builder<B, I> other) {
            super(other);
            this.firstSettleDateOption = other.firstSettleDateOption;
            this.maturityDateOption = other.maturityDateOption;
            this.originalNotionalOption = other.originalNotionalOption;
            this.offeringYieldOption = other.offeringYieldOption;
            this.offeringPriceOption = other.offeringPriceOption;
            this.yieldDayCountOption = other.yieldDayCountOption;
            this.yieldFrequencyOption = other.yieldFrequencyOption;
            this.yieldCompoundingOption = other.yieldCompoundingOption;
            this.priceConventionOption = other.priceConventionOption;
            this.yieldFinalPeriodBasisOption = other.yieldFinalPeriodBasisOption;
            this.yieldBasisGiven = other.yieldBasisGiven;
        }

        /**
         * Create a builder initialized with the field values of the bond passed as an argument. Since
         * bond objects are immutable, there is no point in using a copy constructor. This should be used
         * where a copy of a bond is needed with some modifications.
         *
         * @param other The bond to copy the field values from.
         * @throws NullPointerException if the {@code other} argument is null.
         */
        protected Builder(final Bond other) {
            super(other);
            this.firstSettleDateOption = Optional.of(other.getFirstSettleDate());
            this.maturityDateOption = Optional.of(other.getMaturityDate());
            this.originalNotionalOption = Optional.of(other.getOriginalNotional());
            this.offeringYieldOption = Optional.of(other.getOfferingYield());
            this.offeringPriceOption = Optional.of(other.getOfferingPrice());
            this.yieldDayCountOption = Optional.of(other.getYieldBasis().getDayCount());
            this.yieldFrequencyOption = Optional.of(other.getYieldBasis().getFrequency());
            this.yieldCompoundingOption = Optional.of(other.getYieldBasis().getCompounding());
            this.priceConventionOption = Optional.of(other.getPriceConvention());
            this.yieldFinalPeriodBasisOption = other.getYieldBasis().getFinalPeriodBasis();
            this.yieldBasisGiven = true;
        }

        /**
         * Creates a builder and sets the default values from a specification.
         *
         * @param spec The specification that sets the default values.
         */
        protected Builder(final BondSpec<B, I> spec) {
            this();
            spec.setDefaults(self());
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setMarket(final BondMarket market) {
            super.setMarket(market);
            setYieldBasisFromMarket(market.getDefaultYieldBasis());
            setPriceConvention(market.getDefaultPriceConvention());
            return self();
        }

        /**
         * Sets the yield basis to a market's default, so that the bond takes its yield basis from its market's
         * convention when it is built ({@link #isYieldBasisGiven()} is then {@code false}; F-006 design section 4).
         *
         * @param yieldBasis the market's default yield basis
         */
        protected final void setYieldBasisFromMarket(final InterestRateBasis yieldBasis) {
            this.yieldDayCountOption = Optional.of(yieldBasis.getDayCount());
            this.yieldFrequencyOption = Optional.of(yieldBasis.getFrequency());
            this.yieldCompoundingOption = Optional.of(yieldBasis.getCompounding());
            this.yieldFinalPeriodBasisOption = yieldBasis.getFinalPeriodBasis();
            this.yieldBasisGiven = false;
        }

        /**
         * Whether the caller set the yield basis, or any part of it, since the market's defaults were set. A bond
         * whose yield basis the caller gave uses it as given, with the final-period basis it holds, if any; any
         * other takes its yield basis from its market's convention when it is built (F-006 design section 4).
         *
         * @return {@code true} if the caller set the yield basis
         */
        public boolean isYieldBasisGiven() {
            return yieldBasisGiven;
        }

        /**
         * The final-period basis of the yield basis the caller set ({@link InterestRateBasis#getFinalPeriodBasis()}).
         *
         * @return the final-period basis, or empty for none
         */
        public Optional<InterestRateBasis> getYieldFinalPeriodBasis() {
            return yieldFinalPeriodBasisOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setFirstSettleDate(final LocalDate firstSettlementDate) {
            this.firstSettleDateOption = Optional.of(firstSettlementDate);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<LocalDate> getFirstSettleDate() {
            return firstSettleDateOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setMaturityDate(final LocalDate maturityDate) {
            this.maturityDateOption = Optional.of(maturityDate);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<LocalDate> getMaturityDate() {
            return maturityDateOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setYieldBasis(final InterestRateBasis yieldBasis) {
            this.yieldDayCountOption = Optional.of(yieldBasis.getDayCount());
            this.yieldFrequencyOption = Optional.of(yieldBasis.getFrequency());
            this.yieldCompoundingOption = Optional.of(yieldBasis.getCompounding());
            this.yieldFinalPeriodBasisOption = yieldBasis.getFinalPeriodBasis();
            this.yieldBasisGiven = true;
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setYieldDayCount(final DayCount dayCount) {
            this.yieldDayCountOption = Optional.of(dayCount);
            this.yieldBasisGiven = true;
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<DayCount> getYieldDayCount() {
            return yieldDayCountOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setYieldFrequency(final Frequency frequency) {
            this.yieldFrequencyOption = Optional.of(frequency);
            this.yieldBasisGiven = true;
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Frequency> getYieldFrequency() {
            return yieldFrequencyOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setYieldCompounding(final Compounding compounding) {
            this.yieldCompoundingOption = Optional.of(compounding);
            this.yieldBasisGiven = true;
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Compounding> getYieldCompounding() {
            return yieldCompoundingOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setOriginalNotional(final double notional) {
            this.originalNotionalOption = Optional.of(notional);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Double> getOriginalNotional() {
            return originalNotionalOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setOfferingYield(final double offeringYield) {
            this.offeringYieldOption = Optional.of(offeringYield);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Double> getOfferingYield() {
            return offeringYieldOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setOfferingPrice(final double offeringPrice) {
            this.offeringPriceOption = Optional.of(offeringPrice);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Double> getOfferingPrice() {
            return offeringPriceOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setPriceConvention(final PriceConvention priceConvention) {
            this.priceConventionOption = Optional.of(priceConvention);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<PriceConvention> getPriceConvention() {
            return priceConventionOption;
        }
    }
}
