package com.soliscode.quant.market.us;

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
import com.soliscode.quant.time.daycount.ActualActualICMADayCount;

/**
 * The market where U.S. government-issued bonds, specifically treasury bonds, are bought and sold. Treasury bonds
 * are debt securities issued by the U.S. department of the treasury to fund the governments spending requirements
 * and manage the national debt.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class USTreasuryBondMarket extends AbstractMarket implements BondMarket {

    private static final String NAME = "U.S. Treasury Market";

    /**
     * Default constructor for {@code USTreasuryBondMarket} objects.
     */
    public USTreasuryBondMarket() {
        super(NAME);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The U.S. Treasury market follows the holiday calendar provided by the Securities Industry and Financial Markets
     * Association (SIFMA). The SIFMA holiday calendar is used to determine the business days in the U.S. Treasury
     * market for settlement purposes. It specifies the days when the U.S. Treasury market is closed and no trading or
     * settlement activities take place.
     *
     * @return the calendar {@link Calendars#SIFMA_US}.
     */
    @Override
    public Calendar getDefaultCalendar() {
        return Calendars.SIFMA_US;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The settlement convention for the U.S. Treasury market is known as T+1, which stands for "trade date plus one
     * business day." Under this convention, the settlement of U.S. Treasury trades occurs one business day after the
     * trade date.
     *
     * @return the value 1.
     */
    @Override
    public int getDefaultSettleDelay() {
        return 1;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Yields in the U.S. Treasury market are most often quoted on a semi-annual basis using the Actual/Actual (ICMA)
     * day count convention (see {@link ActualActualICMADayCount}).
     *
     * @return the yield basis {@link InterestRateBases#US_TREASURY_BOND}.
     */
    @Override
    public InterestRateBasis getDefaultYieldBasis() {
        return InterestRateBases.US_TREASURY_BOND;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Interest on U.S. Treasury bonds is most often calculated on a semi-annual basis using the Actual/Actual (ICMA)
     * day count convention (see {@link ActualActualICMADayCount}).
     *
     * @return the interest rate basis {@link InterestRateBases#US_TREASURY_BOND}.
     */
    @Override
    public InterestRateBasis getDefaultCouponRateBasis() {
        return InterestRateBases.US_TREASURY_BOND;
    }

    /**
     * {@inheritDoc}
     * <p>
     * U.S. Treasury bonds are typically issued with a fixed maturity date and do not have call options embedded in
     * their terms. This means that the U.S. government does not have the ability to call back or redeem Treasury
     * bonds before their scheduled maturity.
     *
     * @return the value 0.
     */
    @Override
    public int getDefaultCallNoticeDays() {
        return 0;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When a coupon payment for a U.S. Treasury bond falls on a holiday, the payment date is typically adjusted
     * to the next business day following the holiday.
     *
     * @return the date adjustment {@link DateAdjustments#FOLLOWING}.
     */
    @Override
    public DateAdjustment getDefaultDateAdjustment() {
        return DateAdjustments.FOLLOWING;
    }

    /**
     * {@inheritDoc}
     * @return the roll convention {@link RollConventions#NONE}.
     */
    @Override
    public RollConvention getDefaultRollConvention() {
        return RollConventions.NONE;
    }

    /**
     * {@inheritDoc}
     * <p>
     * U.S. Treasury bonds are not issued with embedded options, so the convention used to calculate yield in
     * market is to assume there are no options.
     *
     * @return the option convention {@link OptionConventions#US_TREASURY}.
     */
    @Override
    public OptionConvention getDefaultOptionConvention() {
        return OptionConventions.US_TREASURY;
    }

    /**
     * {@inheritDoc}
     * <p>
     * TThe convention in the U.S. treasury market is to quote the price without including the accrued interest
     * (i.e. the "Clean" price).
     *
     * @return the price quoting convention {@link PriceConvention#CLEAN_PRICE}.
     */
    @Override
    public PriceConvention getDefaultPriceConvention() {
        return PriceConvention.CLEAN_PRICE;
    }
}
