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

/// The market for U.S. corporate bonds (F-006).
///
/// Its defaults: the SIFMA calendar; settlement one business day after the trade (SEC Rule 15c6-1, as amended in
/// 2024); coupons and yields on 30/360 semiannual (FINRA Rule 11620(b)); 30 days' call notice, as the municipal
/// market's (a default: a bond's call states its own); payments on the following business day; the end-of-month
/// roll; only optimal calls; clean prices; and the street convention of *Standard Securities Calculation Methods*
/// for price and yield ([#MARKET_CONVENTION]).
public class USCorporateBondMarket extends AbstractMarket implements BondMarket {

    /// The street convention for corporates and agencies (F-006 design section 4): time in coupon periods with E the
    /// nominal 360/M days (FINRA Rule 11620(b)), 30/360 PSA for bonds paying on month ends (TBMA *Standard Formulas*
    /// SF E.1), simple interest over the final period (SSCM), accrual by the fraction of the coupon period, discounting
    /// to the scheduled date, no days of notice after trade, zeros on SSCM's periodic convention in half-years counted
    /// back from maturity with simple interest over the final one, interest-at-maturity bonds accruing and yielding
    /// simple interest from the issue date (MSRB Rule G-33(b)(i)(A)'s formula, the one source F-006 has for such
    /// bonds), and a yield solver of 1e-12, 200 evaluations, yields from &minus;50% to 100% (F-006 design section 3.7).
    public static final MarketConvention MARKET_CONVENTION = MarketConvention.builder()
        .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
        .setPeriodLength(CouponPeriodDayCount.PeriodLength.NOMINAL)
        .setMonthEndDayCount(DayCounts.THIRTY_360_PSA)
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
            .build())
        .setYieldSolverConfig(USMarketConventions.YIELD_SOLVER_CONFIG)
        .build();

    /// The days of call notice the market assumes.
    public static final int DEFAULT_CALL_NOTICE_DAYS = 30;

    private static final String NAME = "U.S. Corporate Bond Market";

    /// The U.S. corporate bond market.
    public USCorporateBondMarket() {
        this(NAME);
    }

    /// A market with these defaults and another name, for a subclass.
    ///
    /// @param name the market's name
    protected USCorporateBondMarket(final String name) {
        super(name);
    }

    @Override
    public final Calendar getDefaultCalendar() {
        return Calendars.SIFMA_US;
    }

    @Override
    public final int getDefaultSettleDelay() {
        return 1;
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

    @Override
    public final InterestRateBasis getDefaultYieldBasis() {
        return InterestRateBases.US_CORPORATE_BOND;
    }

    /// {@inheritDoc}
    ///
    /// Corporate and agency coupons accrue on 30/360, semiannually, with no compounding inside a coupon period: a
    /// regular coupon pays 100&middot;R/M and an odd one is prorated (SSCM; FINRA Rule 11620(b); ICMA Rule 251.1's
    /// "annual coupon rate x number of days accrued/number of days in year"). F-006 design section 10.1.
    ///
    /// @return the interest rate basis [InterestRateBases#US_CORPORATE_COUPON].
    @Override
    public final InterestRateBasis getDefaultCouponRateBasis() {
        return InterestRateBases.US_CORPORATE_COUPON;
    }

    @Override
    public final int getDefaultCallNoticeDays() {
        return DEFAULT_CALL_NOTICE_DAYS;
    }

    @Override
    public final DateAdjustment getDefaultDateAdjustment() {
        return DateAdjustments.FOLLOWING;
    }

    @Override
    public final RollConvention getDefaultRollConvention() {
        return RollConventions.DEFAULT;
    }

    @Override
    public final OptionConvention getDefaultOptionConvention() {
        return OptionConventions.ONLY_OPTIMAL_CALLS;
    }

    @Override
    public final PriceConvention getDefaultPriceConvention() {
        return PriceConvention.CLEAN_PRICE;
    }

    /// The street convention, [#MARKET_CONVENTION].
    ///
    /// @return the market convention
    @Override
    public final MarketConvention getMarketConvention() {
        return MARKET_CONVENTION;
    }
}
