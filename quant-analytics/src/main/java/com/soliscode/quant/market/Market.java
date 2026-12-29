/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.Currency;

import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.time.calendar.Calendar;

/**
 * Contains the conventions and default values for a financial market. The predefined {@code Market} instances can be
 * found in the utility class {@link com.soliscode.quant.market.catalog.Markets Markets}. Additional markets can be
 * defined by subclassing the {@code Market}
 * interface.
 * <p>
 * Instances of the {@code Market} interface can be used to set all the default values for a market into a instrument
 * builder. The individual settings can then be overridden as needed.
 * ```java
 *      Bond bond = new FixedCouponBond.Builder()
 *          .setMarket(Markets.US_TREASURY_BOND_MARKET)
 *          // ...
 *          .build();
 * ```
 * Using the market to initialize the builder reduces the amount of code required and allows the developer to initialize
 * the instrument for a market without having to remember all the market conventions.
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @see com.soliscode.quant.market.catalog.Markets
 */
public interface Market {

    /**
     * Gets the name of the market.
     *
     * @return the name of the market.
    */
    String getName();

    /**
     * Gets the currency the market's instruments are denominated in (F-001 requirements D-6, R-30): the currency of
     * an instrument's amounts and of the results the pricing engine gives for it.
     *
     * @return the currency.
     */
    Currency getCurrency();

    /**
     * Gets the default holiday calendar used to determine business days for the market.
     *
     * @return the default holiday calendar.
     */
    Calendar getDefaultCalendar();

    /**
     * Gets the default settlement date offset. The settlement date offset is the time between the trade date and
     * the settlement date.
     *
     * @return the default settlement date offset.
     */
    int getDefaultSettleDelay();

    /**
     * Gets the settlement date offset of a trade made on a date (F-002 requirements R-36): the default one
     * ({@link #getDefaultSettleDelay()}), unless the market's offset changes on a date
     * ({@link BondMarket#getSettlementChange()}). Whatever turns a trade date into a settlement date reads this.
     *
     * @param tradeDate the date the instrument is traded.
     * @return the settlement date offset, in business days.
     */
    default int getSettleDelay(final LocalDate tradeDate) {
        return getDefaultSettleDelay();
    }

    /**
     * Gets the symbol used to retrieve the discount curve used for calculating the present value future cashflows from
     * a market {@link Scenario}.
     *
     * @return The symbol for the discount curve.
     */
    Symbol<ZeroRateCurve> getDiscountCurveSymbol();

    /**
     * Gets the symbol used to retrieve the lattice used for calculating the present value future cashflows from
     * a market {@link Scenario} when using a common lattice for multiple instruments.
     *
     * @return The symbol for the lattice
     */
    default Symbol<RateLattice> getDiscountLatticeSymbol() {
        return Symbol.of(getDiscountCurveSymbol().getKey(), RateLattice.class);
    }

    /**
     * Gets the symbol used to retrieve the volatility for calculating the present value future cashflows from
     * a market {@link Scenario}.
     *
     * @return The symbol for the volatility.
     */
    Symbol<FactorPath<Double>> getVolatilitySymbol();

    /**
     * Gets the default settlement date for a trade date for the market: the market's settle delay for that trade
     * date ({@link #getSettleDelay(LocalDate)}), in business days of its default calendar, after the trade
     * date. See {@link #getSettleDate(LocalDate, int)}.
     *
     * @param tradeDate the date the instrument is traded.
     * @return the date the instrument settles.
     */
    default LocalDate getSettleDate(final LocalDate tradeDate) {
        return getSettleDate(tradeDate, getSettleDelay(tradeDate));
    }

    /**
     * Gets the settlement date for a trade date and a settle delay: the delay, in business days of the market's
     * default calendar, after the trade date. Settlement is counted in business days in every market: regular-way
     * settlement in US securities is "the first business day after the date of the contract" (SEC Rule 15c6-1(a),
     * as amended in 2023, with compliance from 28 May 2024), and in municipal securities the first business day
     * after the trade date (MSRB Rules G-12(b) and G-15(b), as amended effective 28 May 2024). A delay of zero
     * settles on the trade date.
     *
     * @param tradeDate the date the instrument is traded.
     * @param settleDelay the number of business days after the trade that settlement occurs.
     * @return the date the instrument settles.
     * @throws IllegalArgumentException if {@code settleDelay} is negative.
     */
    default LocalDate getSettleDate(final LocalDate tradeDate, final int settleDelay) {
        if (settleDelay < 0) {
            throw new IllegalArgumentException("settleDelay must not be negative: " + settleDelay);
        }
        return getDefaultCalendar().plusBusinessDays(tradeDate, settleDelay);
    }
}
