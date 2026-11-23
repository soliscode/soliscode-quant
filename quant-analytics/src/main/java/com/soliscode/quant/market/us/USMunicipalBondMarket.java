/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.us;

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
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCounts;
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

    /// MSRB Rule G-33's convention (F-006 design section 4): time in coupon periods of G-33(e)'s 30/360 days, E counted
    /// ("the number of days in the interest payment period in which the settlement date falls", G-33(b)), a short first
    /// period measured in its own length from the dated date (G-33(b) with A and E counted in that period, the user's
    /// decision of 2026-11-10, F-006 requirements R-17), simple
    /// interest over the final period (G-33(b)(i)(B)(1)), accrued interest by 30/360 ISDA over 360 (G-33(a)),
    /// discounting to the scheduled date, notice one day after trade (G-15(c)(iv)(B), notice "on the day after trade
    /// date"), zeros compounded semiannually in half-years counted back from maturity (the MSRB's 1982 notice), with
    /// simple interest over the final one, interest-at-maturity bonds accruing and yielding simple interest from the
    /// issue date (G-33(b)(i)(A)), and a yield solver of 1e-12, 200 evaluations, yields from &minus;50% to 100%
    /// (F-006 design section 3.7).
    public static final MarketConvention MARKET_CONVENTION = MarketConvention.builder()
        .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
        .setPeriodLength(CouponPeriodDayCount.PeriodLength.COUNTED)
        .setShortFirstPeriod(CouponPeriodDayCount.ShortFirstPeriod.OWN_LENGTH)
        .setFinalPeriodCompounding(CompoundingMethod.SIMPLE)
        .setAccrualDayCount(DayCounts.THIRTY_360_ISDA)
        .setDiscountTo(MarketConvention.DiscountTo.SCHEDULED_DATE)
        .setNoticeAfterTradeDays(1)
        .setInterestAtMaturityBasis(YieldBasisRule.fromIssueDate(CompoundingMethod.SIMPLE))
        .setInterestAtMaturityAccrualCompounding(CompoundingMethod.SIMPLE)
        .setZeroCouponConvention(ZeroCouponConvention.builder()
            .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
            .setFrequency(Frequency.SEMIANNUAL)
            .setCompounding(CompoundingMethod.PERIODIC)
            .setFinalPeriodCompounding(CompoundingMethod.SIMPLE)
            .build())
        .setYieldSolverConfig(USMarketConventions.YIELD_SOLVER_CONFIG)
        .build();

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
     * Gets the currency of the market: the US dollar.
     *
     * @return {@code USD}.
     */
    @Override
    public final Currency getCurrency() {
        return Currency.getInstance("USD");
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
     * day count convention (see {@link Thirty360ISDADayCount}), with no compounding inside a coupon period: a coupon
     * pays 100&middot;R/M and accrues as "Rate &times; Par &times; days / days in year" (MSRB Rule G-33(a) and
     * (b)(i)(B)). F-006 design section 10.1.
     *
     * @return the interest rate basis {@link InterestRateBases#US_MUNI_COUPON}.
     */
    @Override
    public final InterestRateBasis getDefaultCouponRateBasis() {
        return InterestRateBases.US_MUNI_COUPON;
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
     * MSRB Rule G-33's convention, {@link #MARKET_CONVENTION}.
     */
    @Override
    public final MarketConvention getMarketConvention() {
        return MARKET_CONVENTION;
    }
}
