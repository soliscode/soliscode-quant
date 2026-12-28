/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.quote;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.market.Market;

/**
 * Base class for implementations of the Quote interface. It is sealed, permitting the five quote types that
 * {@link Quote} lists.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract sealed class AbstractQuote implements Quote
        permits PriceQuote, YieldQuote, SpreadQuote, ZSpreadQuote, OASQuote {

    private final LocalDate tradeDate;
    private final LocalDate settleDate;
    private final Market market;

    /**
     * Fields constructor for subclasses of {@code AbstractQuote}.
     * @param tradeDateArg the date the instrument would trade.
     * @param settleDateArg the date the instrument would settle.
     * @param marketArg the market the instrument would be quoted on.
     */
    public AbstractQuote(final LocalDate tradeDateArg, final LocalDate settleDateArg, final Market marketArg) {
        Preconditions.notNull(tradeDateArg, "tradeDate");
        Preconditions.notNull(settleDateArg, "settleDate");
        Preconditions.notNull(marketArg, "market");
        this.tradeDate = tradeDateArg;
        this.settleDate = settleDateArg;
        this.market = marketArg;
    }

    /**
     * Provides a hash code for use by subclasses of {@code AbstractQuote}.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        return Objects.hash(tradeDate, settleDate, market);
    }

    /**
     * Checks if the object is an instance of AbstractQuote that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code AbstractQuote} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof AbstractQuote other)) {
            return false;
        }
        return Objects.equals(tradeDate, other.tradeDate)
                && Objects.equals(settleDate, other.settleDate)
                && Objects.equals(market, other.market);
    }

    /**
     * Gets the date that the instrument would trade.
     * @return the trade date.
     */
    @Override
    public LocalDate getTradeDate() {
        return tradeDate;
    }

    /**
     * Gets the date that the instrument would settle.
     * @return the settle date.
     */
    @Override
    public LocalDate getSettleDate() {
        return settleDate;
    }

    /**
     * Gets the market the instrument would trade on.
     * @return the market.
     */
    @Override
    public Market getMarket() {
        return market;
    }

    /**
     * A builder for subclasses of {@code AbstractQuote}. This class should be used to implement
     * builders for subclasses of {@code AbstractQuote}.
     *
     * @param <B> The most derived builder class that instances will be created of.
     * @param <Q> The quote class that is created by this builder.
     * @author evanbergstrom
     * @since 1.0.0
     */
    protected abstract static class Builder<B extends Builder<B, Q>, Q extends Quote>
            implements com.soliscode.common.core.builder.Builder<B, Q> {

        private Optional<LocalDate> tradeDateOption;
        private Optional<LocalDate> settleDateOption;
        private Optional<Market> marketOption;
        private Optional<Integer> settleDelayOption;

        /**
         * Default constructor for instances of {@code AbstractQuote.Builder}.
         */
        protected Builder() {
            this.tradeDateOption = Optional.empty();
            this.settleDateOption = Optional.empty();
            this.marketOption = Optional.empty();
            this.settleDelayOption = Optional.empty();
        }

        /**
         * Copy constructor for instances of {@code AbstractQuote.Builder}.
         * @param other An instance of the builder to copy.
         */
        protected Builder(final Builder<B, Q> other) {
            this.tradeDateOption = other.tradeDateOption;
            this.settleDateOption = other.settleDateOption;
            this.marketOption = other.marketOption;
            this.settleDelayOption = other.settleDelayOption;
        }

        /**
         * Sets the trade date into the builder.
         * @param tradeDate the trade date for the quote.
         * @return An instance of the builder.
         */
        public B setTradeDate(final LocalDate tradeDate) {
            tradeDateOption = Optional.of(tradeDate);
            return self();
        }

        /**
         * Returns the date the instrument would trade if it has been set into the builder. If it has not been set
         * it will return {@code Optional.empty()}. This method is provided for subclasses to call in the
         * implementation of the {@link #build} method.
         *
         * @return an {@code Optional} containing the trade date if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         */
        protected Optional<LocalDate> getTradeDateOption() {
            return tradeDateOption;
        }

        /**
         * Sets the settlement date into the builder.
         * @param settleDate the settlement date for the quote.
         * @return An instance of the builder.
         */
        public B setSettleDate(final LocalDate settleDate) {
            settleDateOption = Optional.of(settleDate);
            return self();
        }

        /**
         * Returns the date the instrument would settle if it has been set into the builder. If it has not been set
         * it will return {@code Optional.empty()}. This method is provided for subclasses to call in the
         * implementation of the {@link #build} method.
         *
         * @return an {@code Optional} containing the settlement date if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         */
        protected Optional<LocalDate> getSettleDateOption() {
            return settleDateOption;
        }

        /**
         * Sets the market into the builder.
         * @param market the market for the quote.
         * @return An instance of the builder.
         */
        public B setMarket(final Market market) {
            marketOption = Optional.of(market);
            return self();
        }

        /**
         * Returns the market the instrument would trade on if it has been set into the builder. If it has not been set
         * it will return {@code Optional.empty()}. This method is provided for subclasses to call in the
         * implementation of the {@link #build} method.
         *
         * @return an {@code Optional} containing the market if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         */
        protected Optional<Market> getMarketOption() {
            return marketOption;
        }

        /**
         * Sets the settlement date delay into the builder.
         * @param settleDelay the settlement date delay for the quote.
         * @return An instance of the builder.
         */
        public B setSettleDelay(final int settleDelay) {
            settleDelayOption = Optional.of(settleDelay);
            return self();
        }

        /**
         * This method determines the date the instrument would settle on. The settlement date will be
         * determined using the following method in priority order:
         *
         * 1. If the settlement date has been set into the builder, it will be used.
         * 2. If the settle delay has been set into the builder, it will be used to compute the
         *    settlement date from the trade date.
         * 3. If neither the settlement date nor the settle delay has been set into the builder, the
         *    default settle delay for the market will be used to compute the settlement date from the
         *    trade date.
         *
         * This method is provided for subclasses to call in the implementation of the {@link #build} method.
         *
         * @param tradeDate the date the instrument would trade.
         * @param market the market the instrument would trade on.
         * @return  the date the instrument would settle.
         */
        protected LocalDate buildSettleDate(final LocalDate tradeDate, final Market market) {
            return getSettleDateOption().orElseGet(() -> {
                if (settleDelayOption.isPresent()) {
                    return market.getSettleDate(tradeDate, settleDelayOption.get());
                } else {
                    return market.getSettleDate(tradeDate);
                }
            });
        }
    }
}
