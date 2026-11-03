package com.soliscode.quant.market;

import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.curve.ZeroRateCurve;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Utility class for initializing market symbols.
 */
public final class Symbols {

    private static final ConcurrentHashMap<Market, Symbol<ZeroRateCurve>> discountCurveSymbols
            = new ConcurrentHashMap<>();

    private static final ConcurrentHashMap<Market, Symbol<FactorPath<Double>>> volatilitySymbols
            = new ConcurrentHashMap<>();

    private Symbols() {
    }

    /**
     * Set the symbol used to identify the discount curve for a market.
     *
     * @param market the market to set the discount curve for.
     * @param symbol the symbol to use for the discount curve.
     * @throws UnsupportedOperationException if the discount curve symbol has already been set.
     */
    static void setDiscountCurveSymbol(final Market market, final Symbol<ZeroRateCurve> symbol) {
        if (discountCurveSymbols.putIfAbsent(market, symbol) != null) {
            throw new UnsupportedOperationException("Discount curve key for market " + market
                    + " can only be set once.");
        }
    }

    /**
     * Set the symbol used to identify the discount curve for a market.
     *
     * @param market the market to set the discount curve for.
     * @param symbol the symbol to use for the discount curve.
     */
    static void setDiscountCurveSymbolIfAbsent(final Market market, final Symbol<ZeroRateCurve> symbol) {
        discountCurveSymbols.putIfAbsent(market, symbol);
    }

    /**
     * Gets the symbol used to identify the discount curve for a market.
     *
     * @param market the market to get the discount curve symbol for.
     * @return the symbol for the discount curve.
     * @throws UnsupportedOperationException if the volatility symbol has already been set.
     */
    static Symbol<ZeroRateCurve> getDiscountCurveSymbol(final Market market) {
        return discountCurveSymbols.computeIfAbsent(market,
                (m) -> defaultDiscountSymbol(m.getName()));
    }

    /**
     * Set the symbol used to identify the volatility for a market.
     *
     * @param market the market to set the volatility for.
     * @param symbol the symbol to use for the volatility.
     *
     */
    static void setVolatilitySymbol(final Market market, final Symbol<FactorPath<Double>> symbol) {
        if (volatilitySymbols.putIfAbsent(market, symbol) != null) {
            throw new UnsupportedOperationException("Volatility key for market " + market
                    + " can only be set once.");
        }
    }

    /**
     * Set the symbol used to identify the volatility for a market.
     *
     * @param market the market to set the volatility for.
     * @param symbol the symbol to use for the volatility.
     */
    static void setVolatilitySymbolIfAbsent(final Market market, final Symbol<FactorPath<Double>> symbol) {
        volatilitySymbols.putIfAbsent(market, symbol);
    }

    /**
     * Gets the symbol used to identify the volatility for a market.
     *
     * @param market the market to get the discount curve symbol for.
     * @return the symbol for the discount curve.
     */
    static Symbol<FactorPath<Double>> getVolatilitySymbol(final Market market) {
        return volatilitySymbols.computeIfAbsent(market,
                (m) -> Symbol.ofGenericType(market.getName() + " Vol", FactorPath.class));
    }

    /**
     * Creates a default discount symbol for a market based upon the name.
     *
     * @param marketName the name of the market.
     * @return the symbol for the volatility.
     */
    public static Symbol<ZeroRateCurve> defaultDiscountSymbol(final String marketName) {
        return Symbol.of(marketName + " Discount", ZeroRateCurve.class);
    }

    /**
     * Creates a default volatility symbol for a market based upon the market name.
     * @param marketName the name of the market.
     * @return the symbol for the volatility.
     */
    public static Symbol<FactorPath<Double>> defaultVolatilitySymbol(final String marketName) {
        return Symbol.ofGenericType(marketName + " Vol", FactorPath.class);
    }

    /**
     * Clears all the default keys for the markets. This method is only to be used for testing purposes.
     */
    static void clearDefaultSymbols() {
        discountCurveSymbols.clear();
        volatilitySymbols.clear();
    }
}
