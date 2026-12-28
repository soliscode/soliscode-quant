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
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;

/**
 * Quote for an instrument on the market by option adjusted spread.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class OASQuote extends AbstractQuote {

    private final double oas;
    private final Symbol<ZeroRateCurve> discountCurveSymbol;
    private final Symbol<FactorPath<Double>> volatilitySymbol;

    /**
     * Creates a oas quote for the specified price, discount curve,  volatility, and market.
     *
     * @param oasArg              The oas that was quoted to the market.
     * @param discountCurveSymbolArg The discount rate curve that the spread is applied to.
     * @param volatilitySymbolArg The volatility used to build the lattice.
     * @param tradeDate           The date of the quote.
     * @param market              The market the spread was quoted on.
     * @throws NullPointerException if the `benchmarkRateSymbol`, `date`, or `market` arguments are null.
     */
    public OASQuote(final double oasArg, final Symbol<ZeroRateCurve> discountCurveSymbolArg,
            final Symbol<FactorPath<Double>> volatilitySymbolArg, final LocalDate tradeDate,
            final Market market) {
        this(oasArg, discountCurveSymbolArg, volatilitySymbolArg, tradeDate, market.getSettleDate(tradeDate), market);
    }

    /**
     * Creates a oas quote for the specified price, discount curve,  volatility, and market.
     *
     * @param oasArg              The oas that was quoted to the market.
     * @param discountCurveSymbolArg The discount rate curve that the spread is applied to.
     * @param volatilitySymbolArg The volatility used to build the lattice.
     * @param tradeDate           The trade date for the quote.
     * @param settleDate          The settlement date for the quote.
     * @param market              The market the spread was quoted on.
     * @throws NullPointerException if the `benchmarkRateSymbol`, `date`, or `market` arguments are null.
     */
    public OASQuote(final double oasArg, final Symbol<ZeroRateCurve> discountCurveSymbolArg,
            final Symbol<FactorPath<Double>> volatilitySymbolArg, final LocalDate tradeDate,
            final LocalDate settleDate, final Market market) {
        super(tradeDate, settleDate, market);
        Preconditions.notNull(discountCurveSymbolArg, "discountCurveSymbol");
        Preconditions.notNull(volatilitySymbolArg, "volatilitySymbol");
        Preconditions.notNull(tradeDate, "tradeDate");
        Preconditions.notNull(settleDate, "settleDate");
        Preconditions.notNull(market, "market");
        this.oas = oasArg;
        this.discountCurveSymbol = discountCurveSymbolArg;
        this.volatilitySymbol = volatilitySymbolArg;
    }

    /**
     * Provides a hash code for this instance of OASQuote.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hash(oas, discountCurveSymbol, volatilitySymbol);
        return result;
    }

    /**
     * Checks if the object is an instance of OASQuote that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code OASQuote} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof OASQuote other)) {
            return false;
        }
        return Double.doubleToLongBits(oas) == Double.doubleToLongBits(other.oas)
                && Objects.equals(discountCurveSymbol, other.discountCurveSymbol)
                && Objects.equals(volatilitySymbol, other.volatilitySymbol);
    }

    /**
     * Gets the string representation if the quote.
     * @return A string representation of the quote.
     */
    @Override
    public String toString() {
        return "OASQuote [oas=" + oas + ", discountCurveSymbol=" + discountCurveSymbol + ", volatilitySymbol="
                + volatilitySymbol + ", tradeDate=" + getTradeDate() + ", settleDate=" + getSettleDate()
                + ", market=" + getMarket() + "]";
    }

    /**
     * Get the spread for the quote.
     *
     * @return the spread.
     */
    @Override
    public double getValue() {
        return oas;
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
     * Gets the symbol for the volatility used to construct the lattice.
     * @return the volatility symbol.
     */
    public Symbol<FactorPath<Double>> getVolatilitySymbol() {
        return volatilitySymbol;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OASQuote withTradeDate(final LocalDate newTradeDate) {
        if (newTradeDate.equals(getTradeDate())) {
            return this;
        } else {
            return new OASQuote(getValue(), getDiscountCurveSymbol(), getVolatilitySymbol(), newTradeDate, getMarket());
        }
    }

    /**
     * Converts the oas quote to a z-spread quote. This is helpful for converting an OAS quote into a z-spread quote
     * for bonds with no embedded options.
     *
     * @return a z-spread quote.
     */
    public ZSpreadQuote asZSpreadQuote() {
        return new ZSpreadQuote(oas, discountCurveSymbol, getTradeDate(), getSettleDate(), getMarket());
    }

    /**
     * Creates a builder for an instance of {@link OASQuote}.
     * @return An instance of the builder.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * A builder for instances of {@code OASQuote}.
     *
     * @author evanbergstrom
     * @since 1.0.0
     */
    public static class Builder extends AbstractQuote.Builder<Builder, OASQuote> {

        private Optional<Double> oasOption;
        private Optional<Symbol<ZeroRateCurve>> discountCurveSymbolOption;
        private Optional<Symbol<FactorPath<Double>>> volatilitySymbolOption;

        /**
         * Default constructor for instances of {@code OASQuote.Builder}.
         */
        public Builder() {
            super();
            oasOption = Optional.empty();
            discountCurveSymbolOption = Optional.empty();
            volatilitySymbolOption = Optional.empty();
        }

        /**
         * Copy constructor for instances of {@code OASQuote.Builder}.
         * @param other the builder to copy.
         */
        public Builder(final Builder other) {
            super(other);
            oasOption = other.oasOption;
            discountCurveSymbolOption = other.discountCurveSymbolOption;
            volatilitySymbolOption = other.volatilitySymbolOption;
        }

        /**
         * Sets the oas into the builder.
         * @param oas the option adjusted spread for the quote.
         * @return An instance of the builder.
         */
        public Builder setOAS(final double oas) {
            oasOption = Optional.of(oas);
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
         * Sets the volatility symbol into the builder.
         * @param volatilitySymbol the volatility symbol for the quote.
         * @return An instance of the builder.
         */
        public Builder setVolatilitySymbol(final Symbol<FactorPath<Double>> volatilitySymbol) {
            volatilitySymbolOption = Optional.of(volatilitySymbol);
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
        public OASQuote build() {
            double oas = oasOption.orElseThrow(() ->
                new IncompleteBuilderException("missing option adjusted spread")
            );

            final Market market = getMarketOption().orElse(Markets.defaultMarket());

            Symbol<ZeroRateCurve> discountCurveSymbol =
                    discountCurveSymbolOption.orElseGet(market::getDiscountCurveSymbol);

            Symbol<FactorPath<Double>> volatitySymbol = volatilitySymbolOption.orElseGet(market::getVolatilitySymbol);

            final LocalDate tradeDate = getTradeDateOption().orElseThrow(() ->
                new IncompleteBuilderException("missing trade date")
            );

            final LocalDate settleDate = buildSettleDate(tradeDate, market);

            return new OASQuote(oas, discountCurveSymbol, volatitySymbol, tradeDate, settleDate, market);
        }
    }
}
