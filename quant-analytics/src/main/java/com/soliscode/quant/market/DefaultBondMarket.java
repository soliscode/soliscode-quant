/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.calendar.catalog.Calendars;

/**
 * The bond market used to determine the conventions and default values when a specific market has not been
 * provided.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class DefaultBondMarket extends DefaultMarket implements BondMarket {

    /**
     * Default constructor for {@code DefaultBondMarket} objects.
     */
    public DefaultBondMarket() {
    }

    /**
     * Gets the holiday calendar used for the default market. Most markets are closed on the weekend, so the default
     * holiday calendar is {@link Calendars#WEEKENDS_ONLY}.
     *
     * @return the holiday calendar {@code HolidayCalendars.WEEKENDS_ONLY}.
     */
    @Override
    public Calendar getDefaultCalendar() {
        return DEFAULT_CALENDAR;
    }

    /**
     * Gets the settlement date offset for the default market.
     *
     * @return the value {@code 1}.
     */
    @Override
    public int getDefaultSettleDelay() {
        return 1;
    }

    /**
     * Gets the yield basis for the default market. The default yield basis is semi-annual, actual/actual.
     *
     * @return the yield basis {@link InterestRateBases#DEFAULT}
     */
    @Override
    public InterestRateBasis getDefaultYieldBasis() {
        return InterestRateBases.DEFAULT;
    }

    /**
     * Gets the coupon rate basis for the default market. The default interest rate basis is semi-annual,
     * actual/actual.
     *
     * @return the yield basis {@link InterestRateBases#DEFAULT}
     */
    @Override
    public InterestRateBasis getDefaultCouponRateBasis() {
        return InterestRateBases.DEFAULT;
    }

    /**
     * Gets the default number of days in the call notice period for the default market.
     *
     * @return the value {@code 0}.
     */
    @Override
    public int getDefaultCallNoticeDays() {
        return 0;
    }

    /**
     * Gets the default date adjustment convention for the default market.
     *
     * @return the date adjustment convention {@link DateAdjustments#NONE}.
     */
    @Override
    public DateAdjustment getDefaultDateAdjustment() {
        return DateAdjustments.NONE;
    }

    /**
     * Gets the default end of month roll convention for the default market.
     *
     * @return the roll convention {@link RollConventions#DEFAULT}, end of month.
     */
    @Override
    public RollConvention getDefaultRollConvention() {
        return RollConventions.DEFAULT;
    }

    /**
     * Get the default option convention for the default market.
     *
     * @return the default option convention {@link OptionConventions#ALL_OPTIMAL}
     */
    @Override
    public OptionConvention getDefaultOptionConvention() {
        return OptionConventions.ALL_OPTIMAL;
    }

    /**
     * Get the default pricing convention for the default market.
     *
     * @return the default pricing convention {@link PriceConvention#CLEAN_PRICE}
     */
    @Override
    public PriceConvention getDefaultPriceConvention() {
        return PriceConvention.CLEAN_PRICE;
    }
}
