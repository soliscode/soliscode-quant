/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.util.Currency;

import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.catalog.Calendars;

/**
 * The market that is used when no market has been explicitly set for an instrument. If the instrument is a bond,
 * then {@link BondMarket} should be used instead.
 *
 * | Field                  | Default                 |
 * | :--------------------- | :---------------------- |
 * | Calendar               | Weekends Only           |
 * | Settlement Date Offset | 1                       |
 * | Discount Curve Key     | "Discount Curve"        |
 * | Volatility Key         | "Volatility"            |
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class DefaultMarket extends AbstractMarket {

    /**
     * The holiday calendar used for the default market. The value will be {@link Calendars#WEEKENDS_ONLY}.
     * @see Calendars
    */
    public static final Calendar DEFAULT_CALENDAR = Calendars.WEEKENDS_ONLY;

    /**
     * The default number of days between trade and settlement.
     */
    public static final int DEFAULT_SETTLEMENT_DATE_OFFSET = 1;

    /**
     * The discount curve key for the default market if none has been set. To set the default key, see
     * {@link Symbols#setDiscountCurveSymbol(Market, Symbol)}.
     */
    public static final Symbol<ZeroRateCurve> DEFAULT_DISCOUNT_KEY = Symbols.defaultDiscountSymbol(DefaultMarket.NAME);

    /**
     * The discount curve key for the default market if none has been set. To set the default key, see
     * {@link Symbols#setVolatilitySymbol(Market, Symbol)}.
     */
    public static final Symbol<FactorPath<Double>> DEFAULT_VOLATILITY_KEY =
            Symbols.defaultVolatilitySymbol(DefaultMarket.NAME);

    private static final String NAME = "Default";

    /**
     * Default constructor for {@code DefaultMarket} class.
     */
    public DefaultMarket() {
        super(NAME);
    }

    /**
     * {@inheritDoc}
     * Returns the default calendar.
     */
    @Override
    public Calendar getDefaultCalendar() {
        return DEFAULT_CALENDAR;
    }

    /**
     * {@inheritDoc}
     * Returns the value {@value #DEFAULT_SETTLEMENT_DATE_OFFSET}
     */
    @Override
    public int getDefaultSettleDelay() {
        return DEFAULT_SETTLEMENT_DATE_OFFSET;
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
}
