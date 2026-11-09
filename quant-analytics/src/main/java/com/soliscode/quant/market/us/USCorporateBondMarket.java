/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.market.us;

import java.util.Optional;

import com.soliscode.quant.calc.convention.StreetConvention;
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

/// The market for U.S. corporate bonds (F-006, task #29).
///
/// Its defaults: the SIFMA calendar; settlement one business day after the trade (SEC Rule 15c6-1, as amended in
/// 2024); coupons and yields on 30/360 semiannual (FINRA Rule 11620(b)); 30 days' call notice, as the municipal
/// market's (a default: a bond's call states its own); payments on the following business day; the end-of-month
/// roll; only optimal calls; clean prices; and the street convention of *Standard Securities Calculation Methods*
/// ([StreetConvention#US_CORPORATE]) for price and yield.
public class USCorporateBondMarket extends AbstractMarket implements BondMarket {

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

    @Override
    public final InterestRateBasis getDefaultYieldBasis() {
        return InterestRateBases.US_CORPORATE_BOND;
    }

    @Override
    public final InterestRateBasis getDefaultCouponRateBasis() {
        return InterestRateBases.US_CORPORATE_BOND;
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

    @Override
    public final Optional<YieldConvention> getYieldConvention() {
        return Optional.of(StreetConvention.US_CORPORATE);
    }
}
