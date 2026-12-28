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
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/**
 * Quote for an instrument on the market by spread to a benchmark rate.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class SpreadQuote extends AbstractQuote {

    private final double spread;
    private final Symbol<RatePath> benchmarkRateSymbol;

    /**
     * Creates a spread quote for the specified price, benchmark rate and market.
     *
     * @param spreadArg           The spread that was quoted to the market.
     * @param benchmarkRateSymbolArg The benchmark rate that the spread is applied to.
     * @param tradeDate           The date of the quote.
     * @param market              The market the spread was quoted on.
     * @throws NullPointerException if the {@code benchmarkRateKey}, {@code date} or {@code market} arguments are null.
     */
    public SpreadQuote(final double spreadArg, final Symbol<RatePath> benchmarkRateSymbolArg, final LocalDate tradeDate,
            final Market market) {
        this(spreadArg, benchmarkRateSymbolArg, tradeDate, market.getSettleDate(tradeDate), market);
    }

    /**
     * Creates a spread quote for the specified price, benchmark rate and market.
     *
     * @param spreadArg           The spread that was quoted to the market.
     * @param benchmarkRateSymbolArg The benchmark rate that the spread is applied to.
     * @param tradeDate           The date of the quote.
     * @param settleDate          The settlement date for the quote.
     * @param market              The market the spread was quoted on.
     * @throws NullPointerException if the {@code benchmarkRateKey}, {@code date} or {@code market} arguments are null.
     */
    public SpreadQuote(final double spreadArg, final Symbol<RatePath> benchmarkRateSymbolArg, final LocalDate tradeDate,
            final LocalDate settleDate, final Market market) {
        super(tradeDate, settleDate, market);
        Preconditions.notNull(benchmarkRateSymbolArg, "benchmarkRateSymbol");
        this.spread = spreadArg;
        this.benchmarkRateSymbol = benchmarkRateSymbolArg;
    }

    /**
     * Provides a hash code for this instance of SpreadQuote.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hash(spread, benchmarkRateSymbol);
        return result;
    }


    /**
     * Checks if the object is an instance of SpreadQuote that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code SpreadQuote} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof SpreadQuote other)) {
            return false;
        }
        return Double.doubleToLongBits(spread) == Double.doubleToLongBits(other.spread)
                && Objects.equals(benchmarkRateSymbol, other.benchmarkRateSymbol);
    }

    /**
     * Gets the string representation if the quote. For a spread quote, the string will contain the spread, the
     * benchmark symbol, trade date, settlement date, and the market price.
     *
     * @return A string representation of the quote.
     */
    @Override
    public String toString() {
        return "SpreadQuote [spread=" + spread + ", benchmarkRateSymbol=" + benchmarkRateSymbol + ", tradeDate="
                + getTradeDate() + ", settleDate=" + getSettleDate() + ", market=" + getMarket() + "]";
    }

    /**
     * Get the spread for the quote.
     *
     * @return the spread.
     */
    @Override
    public double getValue() {
        return spread;
    }

    /**
     * Gets the benchmark rate that the spread is applied to.
     *
     * @return the benchmark rate key.
     */
    public Symbol<RatePath> getBenchmarkRateSymbol() {
        return benchmarkRateSymbol;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SpreadQuote withTradeDate(final LocalDate newTradeDate) {
        if (newTradeDate.equals(getTradeDate())) {
            return this;
        } else {
            return new SpreadQuote(getValue(), benchmarkRateSymbol, newTradeDate, getMarket());
        }
    }

    /**
     * Converts the spread quote to a yield quote at a trade date with the benchmark rate found in
     * the market scenario.
     * @param scenario the market scenario to get the benchmark rate from.
     * @return a yield quote.
     */
    public YieldQuote asYieldQuote(final Scenario scenario) {
        RatePath benchmarkRate = scenario.requireFactor(benchmarkRateSymbol);
        double yield = benchmarkRate.getAtDate(getTradeDate()) + spread;
        return new YieldQuote(yield, getTradeDate(), getSettleDate(), getMarket());
    }

    /**
     * Creates a builder for an instance of {@link SpreadQuote}.
     * @return An instance of the builder.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * A builder for instances of {@code SpreadQuote}.
     *
     * @author evanbergstrom
     * @since 1.0.0
     */
    public static class Builder extends AbstractQuote.Builder<Builder, SpreadQuote> {

        private Optional<Double> spreadOption;
        private Optional<Symbol<RatePath>> benchmarkRateSymbolOption;

        /**
         * Default constructor for instances of {@code SpreadQuote.Builder}.
         */
        public Builder() {
            super();
            spreadOption = Optional.empty();
            benchmarkRateSymbolOption = Optional.empty();
        }

        /**
         * Copy constructor for instances of {@code SpreadQuote.Builder}.
         * @param other the builder to copy.
         */
        public Builder(final Builder other) {
            super(other);
            spreadOption = other.spreadOption;
            benchmarkRateSymbolOption = other.benchmarkRateSymbolOption;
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
         * Sets the benchmark rate symbol into the builder.
         * @param benchmarkRateSymbol the benchmark rate symbol for the quote.
         * @return An instance of the builder.
         */
        public Builder setBenchmarkRateSymbol(final Symbol<RatePath> benchmarkRateSymbol) {
            benchmarkRateSymbolOption = Optional.of(benchmarkRateSymbol);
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
        public SpreadQuote build() {
            double spread = spreadOption.orElseThrow(() ->
                new IncompleteBuilderException("missing price")
            );

            Symbol<RatePath> benchmarkRateSymbol = benchmarkRateSymbolOption.orElseThrow(() ->
                new IncompleteBuilderException("missing benchmark rate symbol")
            );

            final LocalDate tradeDate = getTradeDateOption().orElseThrow(() ->
                new IncompleteBuilderException("missing trade date")
            );

            final Market market = getMarketOption().orElse(Markets.defaultMarket());
            final LocalDate settleDate = buildSettleDate(tradeDate, market);

            return new SpreadQuote(spread, benchmarkRateSymbol, tradeDate, settleDate, market);
        }
    }
}
