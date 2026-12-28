/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.quote;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;

/**
 * Quote for an instrument on the market by spread to a benchmark rate.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class ZSpreadQuote extends AbstractQuote {

    private final double zSpread;
    private final Symbol<ZeroRateCurve> discountCurveSymbol;

    /**
     * Creates a spread quote for the specified price, benchmark rate and market.
     *
     * @param zSpreadArg          The z-spread that was quoted to the market.
     * @param discountCurveSymbolArg The discount rate curve that the spread is applied to.
     * @param tradeDate  The trade date for the quote.
     * @param market              The market the spread was quoted on.
     * @throws NullPointerException if the `benchmarkRateSymbol`, `date`, or `market` arguments are null.
     */
    public ZSpreadQuote(final double zSpreadArg, final Symbol<ZeroRateCurve> discountCurveSymbolArg,
            final LocalDate tradeDate, final Market market) {
        this(zSpreadArg, discountCurveSymbolArg, tradeDate, market.getSettleDate(tradeDate), market);
    }

    /**
     * Creates a spread quote for the specified price, benchmark rate and market.
     *
     * @param zSpreadArg          The z-spread that was quoted to the market.
     * @param discountCurveSymbolArg The discount rate curve that the spread is applied to.
     * @param tradeDate           The trade date for the quote.
     * @param settleDate          The settlement date for the quote.
     * @param market              The market the spread was quoted on.
     * @throws NullPointerException if the `benchmarkRateSymbol`, `date`, or `market` arguments are null.
     */
    public ZSpreadQuote(final double zSpreadArg, final Symbol<ZeroRateCurve> discountCurveSymbolArg,
            final LocalDate tradeDate, final LocalDate settleDate, final Market market) {
        super(tradeDate, settleDate, market);
        Preconditions.notNull(discountCurveSymbolArg, "discountCurveSymbol");
        Preconditions.notNull(tradeDate, "tradeDate");
        Preconditions.notNull(settleDate, "settleDate");
        Preconditions.notNull(market, "market");
        this.zSpread = zSpreadArg;
        this.discountCurveSymbol = discountCurveSymbolArg;
    }

    /**
     * Provides a hash code for this instance of ZSpreadQuote.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hash(zSpread, discountCurveSymbol);
        return result;
    }

    /**
     * Checks if the object is an instance of ZSpreadQuote that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code ZSpreadQuote} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof ZSpreadQuote other)) {
            return false;
        }
        return Double.doubleToLongBits(zSpread) == Double.doubleToLongBits(other.zSpread)
                && Objects.equals(discountCurveSymbol, other.discountCurveSymbol);
    }

    /**
     * Gets the string representation if the quote.
     * @return A string representation of the quote.
     */
    @Override
    public String toString() {
        return "ZSpreadQuote [zSpread=" + zSpread + ", discountCurveSymbol=" + discountCurveSymbol + ", tradeDate="
                + getTradeDate() + ", settleDate=" + getSettleDate() + ", market=" + getMarket() + "]";
    }

    /**
     * Get the spread for the quote.
     *
     * @return the spread.
     */
    @Override
    public double getValue() {
        return zSpread;
    }

    /**
     * Gets the discount curve that the z-spread is applied to.
     *
     * @return the discount curve key.
     */
    public Symbol<ZeroRateCurve> getDiscountCurveSymbol() {
        return discountCurveSymbol;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ZSpreadQuote withTradeDate(final LocalDate newTradeDate) {
        if (newTradeDate.equals(getTradeDate())) {
            return this;
        } else {
            return new ZSpreadQuote(getValue(), getDiscountCurveSymbol(), newTradeDate, getMarket());
        }
    }

    /**
     * Creates a builder for an instance of {@link ZSpreadQuote}.
     * @return An instance of the builder.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Creates a builder for an instance of {@link YieldQuote} from an existing quote. The market,
     * trade date, and settlement date will be taken from the existing quote.
     * @param quote The existing quote to use to build new quote.
     * @return An instance of the builder.
     */
    public static Builder builder(final Quote quote) {
        Builder builder = new Builder()
            .setTradeDate(quote.getTradeDate())
            .setSettleDate(quote.getSettleDate())
            .setMarket(quote.getMarket());

        if (quote instanceof ZSpreadQuote zSpreadQuote) {
            builder.setSpread(zSpreadQuote.getValue());
            builder.setDiscountCurveSymbol(zSpreadQuote.getDiscountCurveSymbol());
        } else if (quote instanceof OASQuote oasQuote) {
            builder.setDiscountCurveSymbol(oasQuote.getDiscountCurveSymbol());
        }

        return builder;
    }

    /**
     * Creates a builder for an instance of {@link ZSpreadQuote} for an instrument.
     * @param instrument The instrument, or other {@link Quotable}, to build new quote for; the quote takes its market.
     * @return An instance of the builder.
     */
    public static Builder builder(final Quotable instrument) {
        return new Builder()
            .setMarket(instrument.getMarket());
    }

    /**
     * A builder for instances of {@code ZSpreadQuote}.
     *
     * @author evanbergstrom
     * @since 1.0.0
     */
    public static class Builder extends AbstractQuote.Builder<Builder, ZSpreadQuote> {

        private Optional<Double> spreadOption;
        private Optional<Symbol<ZeroRateCurve>> discountCurveSymbolOption;

        /**
         * Default constructor for instances of {@code ZSpreadQuote.Builder}.
         */
        public Builder() {
            super();
            spreadOption = Optional.empty();
            discountCurveSymbolOption = Optional.empty();
        }

        /**
         * Copy constructor for instances of {@code ZSpreadQuote.Builder}.
         * @param other the builder to copy.
         */
        public Builder(final Builder other) {
            super(other);
            spreadOption = other.spreadOption;
            discountCurveSymbolOption = other.discountCurveSymbolOption;
        }

        /**
         * Sets the spread into the builder.
         * @param spread the spread for the quote.
         * @return An instance of the builder.
         */
        public Builder setSpread(final double spread) {
            spreadOption = Optional.of(spread);
            return self();
        }

        /**
         * Sets the discount curve symbol into the builder.
         * @param discountCurveSymbol the discount curve symbol for the quote.
         * @return An instance of the builder.
         */
        public Builder setDiscountCurveSymbol(final Symbol<ZeroRateCurve> discountCurveSymbol) {
            discountCurveSymbolOption = Optional.of(discountCurveSymbol);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder self() {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder copy() {
            return new Builder(this);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public ZSpreadQuote build() {
            double spread = spreadOption.orElseThrow(() ->
                new IncompleteBuilderException("missing price")
            );

            final Market market = getMarketOption().orElse(Markets.defaultMarket());

            Symbol<ZeroRateCurve> discountCurveSymbol =
                    discountCurveSymbolOption.orElseGet(market::getDiscountCurveSymbol);

            final LocalDate tradeDate = getTradeDateOption().orElseThrow(() ->
                new IncompleteBuilderException("missing trade date")
            );

            final LocalDate settleDate = buildSettleDate(tradeDate, market);

            return new ZSpreadQuote(spread, discountCurveSymbol, tradeDate, settleDate, market);
        }
    }
}
