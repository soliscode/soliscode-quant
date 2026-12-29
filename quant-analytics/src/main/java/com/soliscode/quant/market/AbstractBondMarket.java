/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.util.Objects;

import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;

/// Utility class for implementing the [BondMarket] interface.
///
/// @author evanbergstrom
/// @since 1.0
/// @see BondMarket
public abstract class AbstractBondMarket extends AbstractMarket implements BondMarket {

    private final Calendar defaultCalendar;
    private final Calendar defaultPaymentCalendar;
    private final int defaultSettleDelay;
    private final InterestRateBasis defaultYieldBasis;
    private final InterestRateBasis defaultCouponRateBasis;
    private final int defaultCallNoticeDays;
    private final DateAdjustment dateAdjustment;
    private final RollConvention defaultRollConvention;
    private final OptionConvention defaultOptionConvention;
    private final PriceConvention defaultPriceConvention;
    private final MarketConvention marketConvention;

    /// Fields constructor for `CustomBondMarket` objects. Consider using the builder
    /// [BondMarket.Builder] instead of calling this constructor.
    ///
    /// @param name the name of the market;
    /// @param defaultCalendarArg the default holiday calendar used by the market.
    /// @param defaultSettleDelayArg the number of days between trade and settlement.
    /// @param defaultYieldBasisArg the conventional basis used to compute the yield.
    /// @param defaultCouponRateBasisArg the basis used to compute interest payments.
    /// @param defaultCallNoticeDaysArg the number of days a holder must be notified before a call is exercised.
    /// @param dateAdjustmentArg the adjustment used when payments fall on holidays.
    /// @param defaultRollConventionArg the convention used when payments fall on the end of the month.
    /// @param defaultOptionConventionArg the convention used when considering embedded options during calculations.
    /// @param defaultPriceConventionArg the convention used when quoting the price.
    /// @throws IllegalArgumentException if `defaultSettleDelayArg` is negative.
    public AbstractBondMarket(final String name, final Calendar defaultCalendarArg,
            final int defaultSettleDelayArg, final InterestRateBasis defaultYieldBasisArg,
            final InterestRateBasis defaultCouponRateBasisArg, final int defaultCallNoticeDaysArg,
            final DateAdjustment dateAdjustmentArg, final RollConvention defaultRollConventionArg,
            final OptionConvention defaultOptionConventionArg, final PriceConvention defaultPriceConventionArg) {
        this(name, defaultCalendarArg, defaultCalendarArg, defaultSettleDelayArg, defaultYieldBasisArg,
            defaultCouponRateBasisArg, defaultCallNoticeDaysArg, dateAdjustmentArg, defaultRollConventionArg,
            defaultOptionConventionArg, defaultPriceConventionArg);
    }

    /// Fields constructor for `CustomBondMarket` objects with a payment calendar of their own. Consider using the
    /// builder [BondMarket.Builder] instead of calling this constructor.
    ///
    /// @param name the name of the market;
    /// @param defaultCalendarArg the default holiday calendar used by the market.
    /// @param defaultPaymentCalendarArg the holiday calendar whose business days payments are made on.
    /// @param defaultSettleDelayArg the number of days between trade and settlement.
    /// @param defaultYieldBasisArg the conventional basis used to compute the yield.
    /// @param defaultCouponRateBasisArg the basis used to compute interest payments.
    /// @param defaultCallNoticeDaysArg the number of days a holder must be notified before a call is exercised.
    /// @param dateAdjustmentArg the adjustment used when payments fall on holidays.
    /// @param defaultRollConventionArg the convention used when payments fall on the end of the month.
    /// @param defaultOptionConventionArg the convention used when considering embedded options during calculations.
    /// @param defaultPriceConventionArg the convention used when quoting the price.
    /// @throws NullPointerException if `defaultCalendarArg` or `defaultPaymentCalendarArg` is `null`.
    /// @throws IllegalArgumentException if `defaultSettleDelayArg` is negative.
    public AbstractBondMarket(final String name, final Calendar defaultCalendarArg,
            final Calendar defaultPaymentCalendarArg,
            final int defaultSettleDelayArg, final InterestRateBasis defaultYieldBasisArg,
            final InterestRateBasis defaultCouponRateBasisArg, final int defaultCallNoticeDaysArg,
            final DateAdjustment dateAdjustmentArg, final RollConvention defaultRollConventionArg,
            final OptionConvention defaultOptionConventionArg, final PriceConvention defaultPriceConventionArg) {
        super(name);
        this.defaultCalendar = Objects.requireNonNull(defaultCalendarArg, "defaultCalendar");
        this.defaultPaymentCalendar = Objects.requireNonNull(defaultPaymentCalendarArg, "defaultPaymentCalendar");
        this.defaultSettleDelay = requireNonNegativeSettleDelay(defaultSettleDelayArg);
        this.defaultYieldBasis = defaultYieldBasisArg;
        this.defaultCouponRateBasis = defaultCouponRateBasisArg;
        this.defaultCallNoticeDays = defaultCallNoticeDaysArg;
        this.dateAdjustment = dateAdjustmentArg;
        this.defaultRollConvention = defaultRollConventionArg;
        this.defaultOptionConvention = defaultOptionConventionArg;
        this.defaultPriceConvention = defaultPriceConventionArg;
        this.marketConvention = MarketConvention.DEFAULT;
    }

    /// The fields constructor with a payment calendar and a market convention (F-006 design section 4).
    ///
    /// @param name                       the name of the market
    /// @param defaultCalendarArg         the default holiday calendar
    /// @param defaultPaymentCalendarArg  the calendar payments are made by
    /// @param defaultSettleDelayArg      the days from trade to settlement
    /// @param defaultYieldBasisArg       the basis of yields
    /// @param defaultCouponRateBasisArg  the basis of coupons
    /// @param defaultCallNoticeDaysArg   the days of notice before a call
    /// @param dateAdjustmentArg          the adjustment of payment dates
    /// @param defaultRollConventionArg   the roll convention of schedules
    /// @param defaultOptionConventionArg the convention for embedded options
    /// @param defaultPriceConventionArg  the convention for prices
    /// @param marketConventionArg        the market's convention
    /// @throws NullPointerException if a calendar or `marketConventionArg` is `null`
    /// @throws IllegalArgumentException if `defaultSettleDelayArg` is negative
    public AbstractBondMarket(final String name, final Calendar defaultCalendarArg,
            final Calendar defaultPaymentCalendarArg,
            final int defaultSettleDelayArg, final InterestRateBasis defaultYieldBasisArg,
            final InterestRateBasis defaultCouponRateBasisArg, final int defaultCallNoticeDaysArg,
            final DateAdjustment dateAdjustmentArg, final RollConvention defaultRollConventionArg,
            final OptionConvention defaultOptionConventionArg, final PriceConvention defaultPriceConventionArg,
            final MarketConvention marketConventionArg) {
        super(name);
        this.defaultCalendar = Objects.requireNonNull(defaultCalendarArg, "defaultCalendar");
        this.defaultPaymentCalendar = Objects.requireNonNull(defaultPaymentCalendarArg, "defaultPaymentCalendar");
        this.defaultSettleDelay = requireNonNegativeSettleDelay(defaultSettleDelayArg);
        this.defaultYieldBasis = defaultYieldBasisArg;
        this.defaultCouponRateBasis = defaultCouponRateBasisArg;
        this.defaultCallNoticeDays = defaultCallNoticeDaysArg;
        this.dateAdjustment = dateAdjustmentArg;
        this.defaultRollConvention = defaultRollConventionArg;
        this.defaultOptionConvention = defaultOptionConventionArg;
        this.defaultPriceConvention = defaultPriceConventionArg;
        this.marketConvention = Objects.requireNonNull(marketConventionArg, "marketConvention");
    }

    /// Provides a hash code for this object.
    /// @return the hash code.
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hash(defaultCalendar, defaultPaymentCalendar, defaultSettleDelay,
                defaultYieldBasis,
                defaultCouponRateBasis, defaultCallNoticeDays, dateAdjustment, defaultRollConvention,
                defaultOptionConvention, defaultPriceConvention, marketConvention, getSettlementChange(),
                getSettlementRounding());
        return result;
    }

    /// Checks if the object is an instance of bond market that is equal to this one.
    /// @param obj The object to compare
    /// @return `true` if the objects are equal, `false` if they are not.
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof AbstractBondMarket other)) {
            return false;
        }
        return  Objects.equals(defaultCalendar, other.defaultCalendar)
                && Objects.equals(defaultPaymentCalendar, other.defaultPaymentCalendar)
                && Objects.equals(defaultYieldBasis, other.defaultYieldBasis)
                && Objects.equals(defaultCouponRateBasis, other.defaultCouponRateBasis)
                && defaultCallNoticeDays == other.defaultCallNoticeDays
                && Objects.equals(dateAdjustment, other.dateAdjustment)
                && Objects.equals(defaultRollConvention, other.defaultRollConvention)
                && Objects.equals(defaultOptionConvention, other.defaultOptionConvention)
                && defaultPriceConvention == other.defaultPriceConvention
                && Objects.equals(marketConvention, other.marketConvention)
                && getSettlementChange().equals(other.getSettlementChange())
                && getSettlementRounding().equals(other.getSettlementRounding());
    }

    /// Only another `AbstractBondMarket` may equal a bond market: its [#equals(Object)] and [#hashCode()] compare the
    /// bond market's own settings too.
    /// @param other the other market
    /// @return `true` if `other` is an `AbstractBondMarket`.
    @Override
    protected boolean canEqual(final Object other) {
        return other instanceof AbstractBondMarket;
    }

    /// Gets the string representation of the bond market object.
    ///
    /// @return the string representation if the object.
    @Override
    public String toString() {
        return  this.getClass().getSimpleName() + " [name=" + getName() + ", defaultCalendar=" + defaultCalendar
                + ", defaultPaymentCalendar=" + defaultPaymentCalendar + ", defaultSettleDelay=" + defaultSettleDelay
                + ", defaultYieldBasis=" + defaultYieldBasis
                + ", defaultCouponRateBasis=" + defaultCouponRateBasis + ", defaultCallNoticeDays="
                + defaultCallNoticeDays + ", dateAdjustment=" + dateAdjustment + ", defaultRollConvention="
                + defaultRollConvention + ", defaultOptionConvention=" + defaultOptionConvention
                + ", defaultPriceConvention=" + defaultPriceConvention + ", marketConvention=" + marketConvention
                + getSettlementChange().map(change -> ", settlementChange=" + change).orElse("")
                + getSettlementRounding().map(rounding -> ", settlementRounding=" + rounding).orElse("") + "]";
    }

    /// {@inheritDoc}
    @Override
    public Calendar getDefaultCalendar() {
        return defaultCalendar;
    }

    /// {@inheritDoc}
    @Override
    public Calendar getDefaultPaymentCalendar() {
        return defaultPaymentCalendar;
    }

    /// {@inheritDoc}
    @Override
    public int getDefaultSettleDelay() {
        return defaultSettleDelay;
    }

    /// {@inheritDoc}
    @Override
    public InterestRateBasis getDefaultYieldBasis() {
        return defaultYieldBasis;
    }

    /// {@inheritDoc}
    @Override
    public InterestRateBasis getDefaultCouponRateBasis() {
        return defaultCouponRateBasis;
    }

    /// {@inheritDoc}
    @Override
    public int getDefaultCallNoticeDays() {
        return defaultCallNoticeDays;
    }

    /// {@inheritDoc}
    @Override
    public DateAdjustment getDefaultDateAdjustment() {
        return dateAdjustment;
    }

    /// {@inheritDoc}
    @Override
    public RollConvention getDefaultRollConvention() {
        return defaultRollConvention;
    }

    /// {@inheritDoc}
    @Override
    public OptionConvention getDefaultOptionConvention() {
        return defaultOptionConvention;
    }

    /// {@inheritDoc}
    @Override
    public PriceConvention getDefaultPriceConvention() {
        return defaultPriceConvention;
    }

    /// {@inheritDoc}
    @Override
    public MarketConvention getMarketConvention() {
        return marketConvention;
    }

    // A market settles a whole number of business days after the trade (Market#getSettleDate), never before it.
    private static int requireNonNegativeSettleDelay(final int defaultSettleDelay) {
        if (defaultSettleDelay < 0) {
            throw new IllegalArgumentException("defaultSettleDelay must not be negative: " + defaultSettleDelay);
        }
        return defaultSettleDelay;
    }
}
