/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Set;

import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureException;
import com.soliscode.quant.pricing.PricingEngine;

/**
 * This is the interface for bonds that pay a floating rate of interest. The index rate that the coupon rate will
 * is provided to the methods as a {@link RatePath} object. Each method calls {@link Bond}'s facade (F-001 decision
 * D-10), with a scenario holding that rate path, and the curve where it is given one. No class of the library
 * implements it yet; F-002 adds floating-rate instruments.
 */
public interface FloatingRateBond extends Bond {

    /**
     * Gets the factor key used to get the index rates from scenario the are used to calculate the interest payments.
     * @return the index rate factor key.
     */
    Symbol<RatePath> getIndexRateSymbol();

    /**
     * Calculates the present value of the bond from a market quote.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param quote The quote for the bond in the market.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the present value.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double presentValueFromQuote(final Quote quote, final RatePath indexRatePath) {
        return presentValueFromQuote(quote, index(indexRatePath));
    }

    /**
     * Calculates the present value of the bond from a price.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the present value.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double presentValueFromPrice(final LocalDate tradeDate, final double price, final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate).build();
        return presentValueFromQuote(quote, index(indexRatePath));
    }

    /**
     * Calculates the present value of the bond from a yield on its yield basis.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param yield The yield.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the present value.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double presentValueFromYield(final LocalDate tradeDate, final double yield, final RatePath indexRatePath) {
        final YieldQuote quote = YieldQuote.builder(this).setYield(yield).setTradeDate(tradeDate).build();
        return presentValueFromQuote(quote, index(indexRatePath));
    }

    /**
     * Calculates the present value of the bond from a z-spread to a zero-rate curve.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param zSpread The z-spread.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the present value.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double presentValueFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final RatePath indexRatePath) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate).build();
        return presentValueFromQuote(quote, indexAndCurve(indexRatePath, zeroCurve));
    }

    /**
     * Calculates the price of the bond from a market quote.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param quote The quote for the bond in the market.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the price.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double priceFromQuote(final Quote quote, final RatePath indexRatePath) {
        return priceFromQuote(quote, index(indexRatePath));
    }

    /**
     * Calculates the price of the bond from a yield on its yield basis.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param yield The yield.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the price.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double priceFromYield(final LocalDate tradeDate, final double yield, final RatePath indexRatePath) {
        final YieldQuote quote = YieldQuote.builder(this).setYield(yield).setTradeDate(tradeDate).build();
        return priceFromQuote(quote, index(indexRatePath));
    }

    /**
     * Analyzes the bond from a yield on its yield basis: the measures asked for.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param yield The yield.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @param measures The measures to compute.
     * @return the analysis.
     * @throws NullPointerException if {@code measures}, or a measure in it, is {@code null}.
     */
    default Analysis analyzeFromYield(final LocalDate tradeDate, final double yield, final RatePath indexRatePath,
            final Set<? extends Measure<?>> measures) {
        final YieldQuote quote = YieldQuote.builder(this).setYield(yield).setTradeDate(tradeDate).build();
        return analyze(quote, measures, index(indexRatePath));
    }

    /**
     * Calculates the price of the bond from a z-spread to a zero-rate curve.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param zSpread The z-spread.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the price.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double priceFromZSpread(final LocalDate tradeDate, final double zSpread, final ZeroRateCurve zeroCurve,
            final RatePath indexRatePath) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate).build();
        return priceFromQuote(quote, indexAndCurve(indexRatePath, zeroCurve));
    }

    /**
     * Analyzes the bond from a z-spread to a zero-rate curve: the measures asked for.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param zSpread The z-spread.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @param measures The measures to compute.
     * @return the analysis.
     * @throws NullPointerException if {@code measures}, or a measure in it, is {@code null}.
     */
    default Analysis analyzeFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final RatePath indexRatePath, final Set<? extends Measure<?>> measures) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate).build();
        return analyze(quote, measures, indexAndCurve(indexRatePath, zeroCurve));
    }

    /**
     * Calculates the yield of the bond from a market quote.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param quote The quote for the bond in the market.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the yield.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double yieldFromQuote(final Quote quote, final RatePath indexRatePath) {
        return yieldFromQuote(quote, index(indexRatePath));
    }

    /**
     * Calculates the yield of the bond, on its yield basis, from a price.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the yield.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double yieldFromPrice(final LocalDate tradeDate, final double price, final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate).build();
        return yieldFromQuote(quote, index(indexRatePath));
    }

    /**
     * Analyzes the bond from a price: the measures asked for.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @param measures The measures to compute.
     * @return the analysis.
     * @throws NullPointerException if {@code measures}, or a measure in it, is {@code null}.
     */
    default Analysis analyzeFromPrice(final LocalDate tradeDate, final double price, final RatePath indexRatePath,
            final Set<? extends Measure<?>> measures) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate).build();
        return analyze(quote, measures, index(indexRatePath));
    }

    /**
     * Calculates the z-spread of the bond to a zero-rate curve from a price.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the z-spread.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double zSpreadFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve,
            final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate).build();
        return zSpreadFromQuote(quote, indexAndCurve(indexRatePath, zeroCurve));
    }

    /**
     * Analyzes the bond from a price, with a scenario holding a zero-rate curve: the measures asked for.
     *
     * This convenience is for a floating rate bond that needs no market factor but those it is given: it calls
     * the facade with a scenario holding the index's rate path under {@link #getIndexRateSymbol()}, and the curve where
     * it is given one. Its options are exercised by its market's convention; for another, use {@link PricingEngine}
     * with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @param measures The measures to compute.
     * @return the analysis.
     * @throws NullPointerException if {@code measures}, or a measure in it, is {@code null}.
     */
    default Analysis analyzeFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve,
            final RatePath indexRatePath, final Set<? extends Measure<?>> measures) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate).build();
        return analyze(quote, measures, indexAndCurve(indexRatePath, zeroCurve));
    }

    /**
     * The scenario holding the index's rate path.
     *
     * @param indexRatePath the index's rate path.
     * @return the scenario.
     */
    private Scenario index(final RatePath indexRatePath) {
        return Scenario.of(getIndexRateSymbol(), indexRatePath);
    }

    /**
     * The scenario holding the index's rate path and the market's discount curve.
     *
     * @param indexRatePath the index's rate path.
     * @param zeroCurve     the discount curve.
     * @return the scenario.
     */
    private Scenario indexAndCurve(final RatePath indexRatePath, final ZeroRateCurve zeroCurve) {
        return Scenario.builder()
            .addFactor(getIndexRateSymbol(), indexRatePath)
            .addFactor(getMarket().getDiscountCurveSymbol(), zeroCurve)
            .build();
    }
}
