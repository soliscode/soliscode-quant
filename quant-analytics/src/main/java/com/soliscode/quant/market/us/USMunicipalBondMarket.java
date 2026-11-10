package com.soliscode.quant.market.us;

import java.util.Optional;

import com.soliscode.quant.calc.convention.MsrbConvention;
import com.soliscode.quant.calc.convention.YieldConvention;
import com.soliscode.quant.market.AbstractMarket;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;
import com.soliscode.quant.time.daycount.Thirty360ISDADayCount;

/**
 * The municipal bond market is the market where state and local governments issue debt securities, known as municipal
 * bonds, to finance various public projects and initiatives. Municipal bonds are debt instruments issued by
 * government entities such as cities, counties, states, and other public agencies.
 * <p>
 * The interest income earned from most municipal bonds is exempt from federal income taxes, and in some cases, from
 * state and local taxes as well. This tax-exempt status makes municipal bonds particularly appealing to investors in
 * higher tax brackets.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class USMunicipalBondMarket extends AbstractMarket implements BondMarket {

    /** Default number of business days ({@value}) between the trade date and the settlement date. */
    public static final int DEFAULT_SETTLE_DATE_OFFSET = 1;

    /** Default number of days ({@value}) that a call notice must be issued before a call can be exercised. */
    public static final int DEFAULT_CALL_NOTICE_DAYS = 30;

    private static final String NAME = "U.S. Municipal Bond Market";

    /**
     * Default constructor for {@code USMunicipalBondMarket} class.
     */
    public USMunicipalBondMarket() {
        super(NAME);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The U.S. municipal market follows the holiday calendar provided by the Securities Industry and Financial Markets
     * Association (SIFMA). The SIFMA holiday calendar is used to determine the business days in the U.S. municipal
     * market for settlement purposes. It specifies the days when the U.S. municipal market is closed and no trading or
     * settlement activities take place.
     *
     * @return the calendar {@link Calendars#SIFMA_US}.
     */
    @Override
    public final Calendar getDefaultCalendar() {
        return Calendars.SIFMA_US;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The settlement convention for the U.S. municipal market is T+1, "trade date plus one business day": regular-way
     * municipal trades settle on the first business day after the trade date (MSRB Rules G-12(b) and G-15(b), as
     * amended effective 28 May 2024; T+2 before then).
     *
     * @return the settlement delay ({@value DEFAULT_SETTLE_DATE_OFFSET} business day).
     */
    @Override
    public final int getDefaultSettleDelay() {
        return DEFAULT_SETTLE_DATE_OFFSET;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Yields in the U.S. municipal market are most often quoted on a semi-annual basis using an 30/360
     * day count convention (see {@link Thirty360ISDADayCount}).
     *
     * @return the interest rate basis {@link InterestRateBases#US_MUNI_BOND}.
     */
    @Override
    public final InterestRateBasis getDefaultYieldBasis() {
        return InterestRateBases.US_MUNI_BOND;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Interest payments in the U.S. municipal market are most often calculated on a semi-annual basis using an 30/360
     * day count convention (see {@link Thirty360ISDADayCount}).
     *
     * @return the interest rate basis {@link InterestRateBases#US_MUNI_BOND}.
     */
    @Override
    public final InterestRateBasis getDefaultCouponRateBasis() {
        return InterestRateBases.US_MUNI_BOND;
    }

    /**
     * {@inheritDoc}
     * @return the value 30.
     */
    @Override
    public final int getDefaultCallNoticeDays() {
        return DEFAULT_CALL_NOTICE_DAYS;
    }

    /**
     * {@inheritDoc}
     * @return the date adjustment {@link DateAdjustments#FOLLOWING}.
     */
    @Override
    public final DateAdjustment getDefaultDateAdjustment() {
        return DateAdjustments.FOLLOWING;
    }

    /**
     * {@inheritDoc}
     * The end-of-month rule changes only a schedule whose maturity (or last regular date) is a month end.
     * @return the roll convention {@link RollConventions#DEFAULT}, end of month.
     */
    @Override
    public final RollConvention getDefaultRollConvention() {
        return RollConventions.DEFAULT;
    }

    /**
     * {@inheritDoc}
     * @return the option convention {@link OptionConventions#US_MUNICIPAL}.
     */
    @Override
    public final OptionConvention getDefaultOptionConvention() {
        return OptionConventions.US_MUNICIPAL;
    }

    /**
     * {@inheritDoc}
     * @return the price quoting convention {@link PriceConvention#CLEAN_PRICE}.
     */
    @Override
    public final PriceConvention getDefaultPriceConvention() {
        return PriceConvention.CLEAN_PRICE;
    }

    /**
     * {@inheritDoc}
     * <p>
     * F-006: MSRB Rule G-33.
     */
    @Override
    public final Optional<YieldConvention> getYieldConvention() {
        return Optional.of(MsrbConvention.INSTANCE);
    }
}
