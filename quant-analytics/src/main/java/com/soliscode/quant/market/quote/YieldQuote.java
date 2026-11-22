/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.quote;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * Quote for an instrument on the market by yield.
 * <p>
 * A quote may name the basis its yield is stated in ({@link #getBasis()}), such as a Treasury bill's discount rate
 * (simple discount on Actual/360, 31 CFR Part 356, Appendix B, Section VI.A) or its money-market yield (simple
 * interest on Actual/360, Section I.C); a bond prices a quote that names a basis in it, and any other in its own yield
 * basis (F-006 design section 3.6).
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class YieldQuote extends AbstractQuote {

    private final double yield;
    private final @Nullable InterestRateBasis basis;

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
        this.basis = null;
    }

    /**
     * Creates a yield quote for the specified yield, stated in a basis, and market, with its settlement date.
     *
     * @param yieldArg   The yield that was quoted to the market.
     * @param tradeDate  The trade date for the quote.
     * @param settleDate The settlement date for the quote.
     * @param market     The market the yield was quoted on.
     * @param basisArg   The basis the yield is stated in.
     * @throws NullPointerException if an argument is null.
     */
    public YieldQuote(final double yieldArg, final LocalDate tradeDate, final LocalDate settleDate,
            final Market market, final InterestRateBasis basisArg) {
        super(tradeDate, settleDate, market);
        this.yield = yieldArg;
        this.basis = Objects.requireNonNull(basisArg, "basis");
    }

    /**
     * Provides a hash code for this instance of YieldQuote.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Double.hashCode(yield);
        result = prime * result + Objects.hashCode(basis);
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
        return Double.doubleToLongBits(yield) == Double.doubleToLongBits(other.yield)
                && Objects.equals(basis, other.basis);
    }

    /**
     * Gets the string representation if the quote. For a yield quote, the string will contain the yield, the trade
     * date and the market price.
     *
     * @return A string representation of the quote.
     */
    @Override
    public String toString() {
        return "YieldQuote [yield=" + yield + (basis == null ? "" : ", basis=" + basis) + ", tradeDate="
                + getTradeDate() + ", settleDate=" + getSettleDate() + ", market=" + getMarket() + "]";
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
     * Gets the basis the yield is stated in, if the quote names one.
     *
     * @return the basis, or empty for the bond's own yield basis.
     */
    public Optional<InterestRateBasis> getBasis() {
        return Optional.ofNullable(basis);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public YieldQuote withTradeDate(final LocalDate newTradeDate) {
        if (newTradeDate.equals(getTradeDate())) {
            return this;
        } else if (basis == null) {
           return new YieldQuote(getValue(), newTradeDate, getMarket());
        } else {
           return new YieldQuote(getValue(), newTradeDate, getMarket().getSettleDate(newTradeDate), getMarket(),
               basis);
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

        if (quote instanceof YieldQuote yieldQuote) {
            builder.setYield(quote.getValue());
            yieldQuote.getBasis().ifPresent(builder::setBasis);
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
     * A builder for instances of {@code YieldQuote}.
     *
     * @author evanbergstrom
     * @since 1.0.0
     */
    public static class Builder extends AbstractQuote.Builder<Builder, YieldQuote> {

        private Optional<Double> yieldOption;
        private Optional<InterestRateBasis> basisOption = Optional.empty();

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
            basisOption = other.basisOption;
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
         * Sets the basis the yield is stated in.
         * @param basis the basis of the yield.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code basis} is null.
         */
        public Builder setBasis(final InterestRateBasis basis) {
            basisOption = Optional.of(Objects.requireNonNull(basis, "basis"));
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
        public YieldQuote build() {
            double yield = yieldOption.orElseThrow(() ->
                new IncompleteBuilderException("missing price")
            );

            final LocalDate tradeDate = getTradeDateOption().orElseThrow(() ->
                new IncompleteBuilderException("missing trade date")
            );

            final Market market = getMarketOption().orElse(Markets.defaultMarket());
            final LocalDate settleDate = buildSettleDate(tradeDate, market);

            return basisOption.map(quoted -> new YieldQuote(yield, tradeDate, settleDate, market, quoted))
                .orElseGet(() -> new YieldQuote(yield, tradeDate, settleDate, market));
        }
    }
}
