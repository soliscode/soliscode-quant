package com.soliscode.quant.market;

import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.calendar.Calendar;

import java.util.Objects;

/// Utility class for implementing the [BondMarket] interface.
///
/// @author evanbergstrom
/// @since 1.0
/// @see BondMarket
public abstract class AbstractBondMarket extends AbstractMarket implements BondMarket {

    private final Calendar defaultCalendar;
    private final int defaultSettleDelay;
    private final InterestRateBasis defaultYieldBasis;
    private final InterestRateBasis defaultCouponRateBasis;
    private final int defaultCallNoticeDays;
    private final DateAdjustment dateAdjustment;
    private final RollConvention defaultRollConvention;
    private final OptionConvention defaultOptionConvention;
    private final PriceConvention defaultPriceConvention;

    /// Fields constructor for `CustomBondMarket` objects. Consider using the builder
    /// [BondMarket.Builder] instead of calling this constructor.
    ///
    /// @param name the name of the market;
    /// @param defaultCalendar the default holiday calendar used by the market.
    /// @param defaultSettleDelay the number of days between trade and settlement.
    /// @param defaultYieldBasis the conventional basis used to compute the yield.
    /// @param defaultCouponRateBasis the basis used to compute interest payments.
    /// @param defaultCallNoticeDays the number of days a holder must be notified before a call is exercised.
    /// @param dateAdjustment the adjustment used when payments fall on holidays.
    /// @param defaultRollConvention the convention used when payments fall on the end of the month.
    /// @param defaultOptionConvention the convention used when considering embedded options during calculations.
    /// @param defaultPriceConvention the convention used when quoting the price.
    public AbstractBondMarket(final String name, final Calendar defaultCalendar,
            final int defaultSettleDelay, final InterestRateBasis defaultYieldBasis,
            final InterestRateBasis defaultCouponRateBasis, final int defaultCallNoticeDays,
            final DateAdjustment dateAdjustment, final RollConvention defaultRollConvention,
            final OptionConvention defaultOptionConvention, final PriceConvention defaultPriceConvention) {
        super(name);
        this.defaultCalendar = defaultCalendar;
        this.defaultSettleDelay = defaultSettleDelay;
        this.defaultYieldBasis = defaultYieldBasis;
        this.defaultCouponRateBasis = defaultCouponRateBasis;
        this.defaultCallNoticeDays = defaultCallNoticeDays;
        this.dateAdjustment = dateAdjustment;
        this.defaultRollConvention = defaultRollConvention;
        this.defaultOptionConvention = defaultOptionConvention;
        this.defaultPriceConvention = defaultPriceConvention;
    }

    /// Provides a hash code for this object.
    /// @return the hash code.
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hash(defaultCalendar, defaultSettleDelay, defaultYieldBasis,
                defaultCouponRateBasis, defaultCallNoticeDays, dateAdjustment, defaultRollConvention,
                defaultOptionConvention, defaultPriceConvention);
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
                && Objects.equals(defaultYieldBasis, other.defaultYieldBasis)
                && Objects.equals(defaultCouponRateBasis, other.defaultCouponRateBasis)
                && defaultCallNoticeDays == other.defaultCallNoticeDays
                && Objects.equals(dateAdjustment, other.dateAdjustment)
                && Objects.equals(defaultRollConvention, other.defaultRollConvention)
                && Objects.equals(defaultOptionConvention, other.defaultOptionConvention)
                && defaultPriceConvention == other.defaultPriceConvention;
    }

    /// Gets the string representation of the bond market object.
    ///
    /// @return the string representation if the object.
    @Override
    public String toString() {
        return  this.getClass().getSimpleName() + " [name=" + getName() + ", defaultCalendar=" + defaultCalendar
                + ", defaultSettleDelay=" + defaultSettleDelay + ", defaultYieldBasis=" + defaultYieldBasis
                + ", defaultCouponRateBasis=" + defaultCouponRateBasis + ", defaultCallNoticeDays="
                + defaultCallNoticeDays + ", dateAdjustment=" + dateAdjustment + ", defaultRollConvention="
                + defaultRollConvention + ", defaultOptionConvention=" + defaultOptionConvention
                + ", defaultPriceConvention=" + defaultPriceConvention + "]";
    }

    /// {@inheritDoc}
    @Override
    public Calendar getDefaultCalendar() {
        return defaultCalendar;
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
}
