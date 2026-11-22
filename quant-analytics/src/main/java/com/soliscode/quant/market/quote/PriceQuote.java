/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.quote;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;

/**
 * Quote for an instrument on a market by price.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class PriceQuote extends AbstractQuote {

    private final double price;

    /**
     * Creates a price quote for the specified price and market. The settlement date will be determined
     * using the default settle delay for the market. Consider using the builder for {@code PriceQuote} instead of
     * calling this constructor.
     * ```java
     *  PriceQuote quote = PriceQuote.builder()
     *      .setPrice(price)
     *      .setTradeDate(tradeDate)
     *      .setMarket(market)
     *      .build();
     * ```
     *
     * @param priceArg  The price that was quoted to the market.
     * @param tradeDate  The trade date for the quote.
     * @param market The market the price was quoted on.
     * @throws NullPointerException if the {@code tradeDate} or {@code market} parameters are null.
     */
    public PriceQuote(final double priceArg, final LocalDate tradeDate, final Market market) {
        this(priceArg, tradeDate, market.getSettleDate(tradeDate), market);
    }

    /**
     * Creates a price quote for the specified price and market. This constructor accepts the settlement date
     * to support non-standard settlement. Consider using the builder for {@code PriceQuote} instead of
     * calling this constructor.
     * ```java
     *  PriceQuote quote = PriceQuote.builder()
     *      .setPrice(price)
     *      .setTradeDate(tradeDate)
     *      .setSettleDate(settleDate)
     *      .setMarket(market)
     *      .build();
     * ```
     *
     * @param priceArg  The price that was quoted to the market.
     * @param tradeDate  The trade date for the quote.
     * @param settleDate  The settlement date for the quote.
     * @param market The market the price was quoted on.
     * @throws NullPointerException if the {@code tradeDate}, {@code settleDate}, or {@code market} parameters are null.
     */
    public PriceQuote(final double priceArg, final LocalDate tradeDate, final LocalDate settleDate,
        final Market market) {
        super(tradeDate, settleDate, market);
        this.price = priceArg;
    }

    /**
     * Provides a hash code for this instance of PriceQuote.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hash(price, getTradeDate(), getSettleDate(), getMarket());
        return result;
    }

    /**
     * Checks if the object is an instance of PriceQuote that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code PriceQuote} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof PriceQuote other)) {
            return false;
        }
        return Double.doubleToLongBits(price) == Double.doubleToLongBits(other.price);
    }

    /**
     * Gets the string representation if the quote. For a price quote,
     * the string will contain the price, the date and the market.
     *
     * @return A string representation of the quote.
     */
    @Override
    public String toString() {
        return "PriceQuote [price=" + price + ", date=" + getTradeDate() + ", market=" + getMarket() + "]";
    }

    /**
     * Get the price for the quote.
     *
     * @return the price.
     */
    @Override
    public double getValue() {
        return price;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PriceQuote withTradeDate(final LocalDate newDate) {
        if (newDate.equals(getTradeDate())) {
            return this;
        } else {
            return new PriceQuote(getValue(), newDate, getMarket());
        }
    }

    /**
     * Creates a builder for an instance of {@link PriceQuote}.
     * @return An instance of the builder.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Creates a builder for an instance of {@link PriceQuote} from an existing quote. The market,
     * trade date, and settlement date will be taken from the existing quote.
     * @param quote The existing quote to use to build new quote.
     * @return An instance of the builder.
     */
    public static Builder builder(final Quote quote) {
        Builder builder = new Builder()
            .setTradeDate(quote.getTradeDate())
            .setSettleDate(quote.getSettleDate())
            .setMarket(quote.getMarket());

        if (quote instanceof PriceQuote) {
            builder.setPrice(quote.getValue());
        }

        return builder;
    }

    /**
     * Creates a builder for an instance of {@link PriceQuote} for an instrument.
     * @param instrument The instrument, or other {@link Quotable}, to build new quote for; the quote takes its market.
     * @return An instance of the builder.
     */
    public static Builder builder(final Quotable instrument) {
        return new Builder()
            .setMarket(instrument.getMarket());
    }

    /**
     * A builder for instances of {@code PriceQuote}.
     *
     * @author evanbergstrom
     * @since 1.0.0
     */
    public static class Builder extends AbstractQuote.Builder<Builder, PriceQuote> {

        private Optional<Double> priceOption;

        /**
         * Default constructor for instances of {@code PriceQuote.Builder}.
         */
        public Builder() {
            super();
            priceOption = Optional.empty();
        }

        /**
         * Copy constructor for instances of {@code PriceQuote.Builder}.
         * @param other the builder to copy.
         */
        public Builder(final Builder other) {
            super(other);
            priceOption = other.priceOption;
        }

        /**
         * Sets the price into the builder.
         * @param price the price for the quote.
         * @return An instance of the builder.
         */
        public Builder setPrice(final double price) {
            priceOption = Optional.of(price);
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
        public PriceQuote build() {
            double price = priceOption.orElseThrow(() ->
                new IncompleteBuilderException("missing price")
            );

            final LocalDate tradeDate = getTradeDateOption().orElseThrow(() ->
                new IncompleteBuilderException("missing trade date")
            );

            final Market market = getMarketOption().orElse(Markets.defaultMarket());
            final LocalDate settleDate = buildSettleDate(tradeDate, market);

            return new PriceQuote(price, tradeDate, settleDate, market);
        }
    }
}
