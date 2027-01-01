/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.Currency;
import java.util.Objects;

import com.soliscode.quant.time.calendar.Calendar;

/// The market that interest-rate swaps in a currency trade in: the currency, the calendar, and how long after the
/// trade a new swap usually starts (F-002 design section 11).
///
/// A swap is valued on the trade date, so that its value holds every payment not yet made, and the market's settlement
/// delay is 0. The spot lag says only when a new swap starts ([#getSpotDate(LocalDate)]).
///
/// The symbol of the discount curve is made from the market's name, so a market made from this one by
/// [#withSpotLag(int)] or [#withCalendar(Calendar)] has the same curve.
public final class SwapMarket extends AbstractMarket {

    private final Currency currency;
    private final Calendar calendar;
    private final int spotLag;

    /// Makes a market.
    ///
    /// @param nameArg     the name, which the symbols of its curve and its volatility are made from.
    /// @param currencyArg the currency.
    /// @param calendarArg the calendar.
    /// @param spotLagArg  the business days from the trade to the usual start of a new swap.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `spotLag` if it is negative.
    public SwapMarket(final String nameArg, final Currency currencyArg, final Calendar calendarArg,
            final int spotLagArg) {
        super(nameArg);
        this.currency = Objects.requireNonNull(currencyArg, "currency");
        this.calendar = Objects.requireNonNull(calendarArg, "calendar");
        this.spotLag = spotLagArg;
        if (spotLagArg < 0) {
            throw new IllegalArgumentException("spotLag must not be negative: " + spotLagArg);
        }
    }

    /// Returns this market with another spot lag.
    ///
    /// @param newSpotLag the business days from the trade to the usual start of a new swap.
    /// @return the market.
    /// @throws IllegalArgumentException naming `spotLag` if it is negative.
    public SwapMarket withSpotLag(final int newSpotLag) {
        return new SwapMarket(getName(), currency, calendar, newSpotLag);
    }

    /// Returns this market with another calendar.
    ///
    /// @param newCalendar the calendar.
    /// @return the market.
    /// @throws NullPointerException if `newCalendar` is `null`.
    public SwapMarket withCalendar(final Calendar newCalendar) {
        return new SwapMarket(getName(), currency, newCalendar, spotLag);
    }

    @Override
    public Currency getCurrency() {
        return currency;
    }

    @Override
    public Calendar getDefaultCalendar() {
        return calendar;
    }

    /// Returns 0: a swap is valued on the trade date.
    ///
    /// @return 0.
    @Override
    public int getDefaultSettleDelay() {
        return 0;
    }

    /// Returns how long after the trade a new swap usually starts.
    ///
    /// @return the business days.
    public int getSpotLag() {
        return spotLag;
    }

    /// Returns the usual start of a swap traded on a date: the spot lag after it, on the market's calendar.
    ///
    /// @param tradeDate the trade date.
    /// @return the date.
    /// @throws NullPointerException if `tradeDate` is `null`.
    public LocalDate getSpotDate(final LocalDate tradeDate) {
        return calendar.plusBusinessDays(Objects.requireNonNull(tradeDate, "tradeDate"), spotLag);
    }

    /// Compares the name, the currency, the calendar and the spot lag.
    ///
    /// @param obj the other object.
    /// @return `true` if it is a swap market with the same four.
    @Override
    public boolean equals(final Object obj) {
        return super.equals(obj) && obj instanceof SwapMarket other && currency.equals(other.currency)
                && spotLag == other.spotLag;
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), currency, spotLag);
    }

    @Override
    protected boolean canEqual(final Object other) {
        return other instanceof SwapMarket;
    }
}
