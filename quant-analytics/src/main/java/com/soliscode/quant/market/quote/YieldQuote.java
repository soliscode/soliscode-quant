package com.soliscode.quant.market.quote;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.Instrument;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.Markets;

/**
 * Quote for an instrument on the market by yield.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class YieldQuote extends AbstractQuote {

    private final double yield;

    /**
     * Creates a yield quote for the specified yield and market. The settlement date will be determined
     * using the default settle delay for the market. Consider using the builder for {@code YieldQuote} instead of
     * calling this constructor.
     * ```java
     *  YieldQuote quote = YieldQuote.builder()
     *      .setYield(yield)
     *      .setTradeDate(tradeDate)
     *      .setMarket(market)
     *      .build();
     * ```
     *
     * @param yieldArg  The yield that was quoted to the market.
     * @param tradeDate  The trade date for the quote.
     * @param market The market the yield was quoted on.
     * @throws NullPointerException if the market parameter is null.
     */
    public YieldQuote(final double yieldArg, final LocalDate tradeDate, final Market market) {
        this(yieldArg, tradeDate, market.getSettleDate(tradeDate), market);
    }

    /**
     * Creates a yield quote for the specified yield and market. This constructor accepts the settlement date
     * to support non-standard settlement. Consider using the builder for {@code YieldQuote} instead of
     * calling this constructor.
     * ```java
     *  YieldQuote quote = YieldQuote.builder()
     *      .setYield(yield)
     *      .setTradeDate(tradeDate)
     *      .setSettleDate(settleDate)
     *      .setMarket(market)
     *      .build();
     * ```
     *
     * @param yieldArg  The yield that was quoted to the market.
     * @param tradeDate  The trade date for the quote.
     * @param settleDate  The settlement date for the quote.
     * @param market The market the yield was quoted on.
     * @throws NullPointerException if the market parameter is null.
     */
    public YieldQuote(final double yieldArg, final LocalDate tradeDate, final LocalDate settleDate,
            final Market market) {
        super(tradeDate, settleDate, market);
        this.yield = yieldArg;
    }

    /**
     * Provides a hash code for this instance of YieldQuote.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hash(yield);
        return result;
    }

    /**
     * Checks if the object is an instance of YieldQuote that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code YieldQuote} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof YieldQuote other)) {
            return false;
        }
        return Double.doubleToLongBits(yield) == Double.doubleToLongBits(other.yield);
    }

    /**
     * Gets the string representation if the quote. For a yield quote, the string will contain the yield, the trade
     * date and the market price.
     *
     * @return A string representation of the quote.
     */
    @Override
    public String toString() {
        return "YieldQuote [yield=" + yield + ", tradeDate=" + getTradeDate() + ", settleDate=" + getSettleDate()
                + ", market=" + getMarket() + "]";
    }

    /**
     * Get the yield for the quote.
     *
     * @return the yield.
     */
    @Override
    public double getValue() {
        return yield;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public YieldQuote withTradeDate(final LocalDate newTradeDate) {
        if (newTradeDate.equals(getTradeDate())) {
            return this;
        } else {
           return new YieldQuote(getValue(), newTradeDate, getMarket());
        }
    }

    /**
     * Creates a builder for an instance of {@link YieldQuote}.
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

        if (quote instanceof YieldQuote) {
            builder.setYield(quote.getValue());
        }

        return builder;
    }

    /**
     * Creates a builder for an instance of {@link PriceQuote} for an instrument.
     * @param instrument The instrument to build new quote for.
     * @return An instance of the builder.
     */
    public static Builder builder(final Instrument<?> instrument) {
        return new Builder()
            .setMarket(instrument.getMarket());
    }

    /**
     * A builder for instances of {@code YieldQuote}.
     *
     * @author evanbergstrom
     * @since 1.0.0
     */
    public static class Builder extends AbstractQuote.Builder<Builder, YieldQuote> {

        private Optional<Double> yieldOption;

        /**
         * Default constructor for instances of {@code YieldQuote.Builder}.
         */
        public Builder() {
            super();
            yieldOption = Optional.empty();
        }

        /**
         * Copy constructor for instances of {@code YieldQuote.Builder}.
         * @param other the builder to copy.
         */
        public Builder(final Builder other) {
            super(other);
            yieldOption = other.yieldOption;
        }

        /**
         * Sets the yield into the builder.
         * @param yield the yield for the quote.
         * @return An instance of the builder.
         */
        public Builder setYield(final double yield) {
            yieldOption = Optional.of(yield);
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
        public @NotNull Builder copy() {
            return new Builder(this);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public @NotNull YieldQuote build() {
            double yield = yieldOption.orElseThrow(() ->
                new IncompleteBuilderException("missing price")
            );

            final LocalDate tradeDate = getTradeDateOption().orElseThrow(() ->
                new IncompleteBuilderException("missing trade date")
            );

            final Market market = getMarketOption().orElse(Markets.defaultMarket());
            final LocalDate settleDate = buildSettleDate(tradeDate, market);

            return new YieldQuote(yield, tradeDate, settleDate, market);
        }
    }
}
