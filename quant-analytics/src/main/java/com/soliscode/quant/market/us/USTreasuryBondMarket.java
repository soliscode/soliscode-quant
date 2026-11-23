/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.us;

import java.time.Period;
import java.util.Currency;

import com.soliscode.quant.market.AbstractMarket;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.YieldBasisRule;
import com.soliscode.quant.market.ZeroCouponConvention;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.ActualActualICMADayCount;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;

/**
 * The market where U.S. government-issued bonds, specifically treasury bonds, are bought and sold. Treasury bonds
 * are debt securities issued by the U.S. department of the treasury to fund the governments spending requirements
 * and manage the national debt.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class USTreasuryBondMarket extends AbstractMarket implements BondMarket {

    /// The street convention for Treasuries (F-006 design section 4): time in coupon periods of actual days, E the
    /// period's actual length (31 CFR Part 356, Appendix B, "r" and "s"), simple interest over the final period (SSCM),
    /// accrual by the fraction of the coupon period (Appendix B, Section I.D.2), discounting to the scheduled date, no
    /// days of notice after trade, and a yield solver of 1e-12, 200 evaluations, yields from &minus;50% to 100% (F-006
    /// design section 3.7).
    /// Zeros of an original term of one year or less (bills) take Appendix B Section VI's basis; other zeros SSCM's
    /// periodic convention in half-years counted back from maturity, with simple interest over the final one.
    /// Interest-at-maturity bonds accrue simple interest and yield simple interest from the issue date: MSRB Rule
    /// G-33(b)(i)(A)'s formula, the one source F-006 has for such bonds, read as every US market's.
    public static final MarketConvention MARKET_CONVENTION = MarketConvention.builder()
        .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
        .setPeriodLength(CouponPeriodDayCount.PeriodLength.COUNTED)
        .setFinalPeriodCompounding(CompoundingMethod.SIMPLE)
        .setAccrualByCouponPeriodFraction()
        .setDiscountTo(MarketConvention.DiscountTo.SCHEDULED_DATE)
        .setNoticeAfterTradeDays(0)
        .setInterestAtMaturityBasis(YieldBasisRule.fromIssueDate(CompoundingMethod.SIMPLE))
        .setInterestAtMaturityAccrualCompounding(CompoundingMethod.SIMPLE)
        .setZeroCouponConvention(ZeroCouponConvention.builder()
            .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
            .setFrequency(Frequency.SEMIANNUAL)
            .setCompounding(CompoundingMethod.PERIODIC)
            .setFinalPeriodCompounding(CompoundingMethod.SIMPLE)
            .setShortTerm(Period.ofYears(1), YieldBasisRule.actualOverY(CompoundingMethod.SIMPLE_FRACTION))
            .build())
        .setYieldSolverConfig(USMarketConventions.YIELD_SOLVER_CONFIG)
        .build();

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
     * Treasury pays interest and principal on the days the Federal Reserve is open: "If any principal or interest
     * payment date is a Saturday, Sunday, or other day on which the Federal Reserve System is not open for business,
     * we will make the payment (without additional interest) on the next business day" (31 CFR 356.30(a)). The
     * Federal Reserve is open on days the SIFMA calendar closes, such as Good Friday, so payments are adjusted by its
     * calendar and settlement by SIFMA's.
     *
     * @return the calendar {@link Calendars#US_FEDERAL_RESERVE}.
     */
    @Override
    public Calendar getDefaultPaymentCalendar() {
        return Calendars.US_FEDERAL_RESERVE;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The settlement convention for the U.S. Treasury market is known as T+1, which stands for "trade date plus one
     * business day." Under this convention, the settlement of U.S. Treasury trades occurs one business day after the
     * trade date, on the SIFMA calendar. It is market practice: SEC Rule 15c6-1(a) exempts government securities.
     *
     * @return the value 1.
     */
    @Override
    public int getDefaultSettleDelay() {
        return 1;
    }

    /**
     * Gets the currency of the market: the US dollar.
     *
     * @return {@code USD}.
     */
    @Override
    public Currency getCurrency() {
        return Currency.getInstance("USD");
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
     * day count convention (see {@link ActualActualICMADayCount}), with no compounding inside a coupon period:
     * "annual coupon rate x number of days accrued/number of days in year" (ICMA Rule 251.1), and a regular coupon of
     * 100&middot;R/M (SSCM; 31 CFR Part 356, Appendix B). F-006 design section 10.1.
     *
     * @return the interest rate basis {@link InterestRateBases#US_TREASURY_COUPON}.
     */
    @Override
    public InterestRateBasis getDefaultCouponRateBasis() {
        return InterestRateBases.US_TREASURY_COUPON;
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
     * Treasury notes and bonds that mature at a month end pay interest on the "last calendar day" of the month
     * (Treasury offering announcements, for example the 5-year note V-2030, CUSIP 91282CMQ1, February 20, 2025).
     * @return the roll convention {@link RollConventions#DEFAULT}, end of month.
     */
    @Override
    public RollConvention getDefaultRollConvention() {
        return RollConventions.DEFAULT;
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

    /**
     * {@inheritDoc}
     * <p>
     * The street convention with actual days, {@link #MARKET_CONVENTION}.
     */
    @Override
    public MarketConvention getMarketConvention() {
        return MARKET_CONVENTION;
    }
}
