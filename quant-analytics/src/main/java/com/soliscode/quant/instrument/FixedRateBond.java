/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Set;

import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureException;
import com.soliscode.quant.pricing.PricingEngine;

/**
 * This is the interface for bonds that pay a fixed rate of interest. This does not mean that the accrual rate cannot
 * change over the life of the bond, but that the accrual for any period is fixed and know at the time of issuance of
 * the bond. This contrasts with a floating rate bond where the rate of accrual can vary based upon market conditions
 * and is not known at the time of issuance.
 *
 * Because the rate is known, these calculations do not need any parameters to facilitate calculation of the accrual
 * rate over time, such as an index path or rate path. Each calls {@link Bond}'s facade (F-001 decision D-10), with a
 * scenario holding the curve it is given, or an empty one.
 *
 */
public interface FixedRateBond extends Bond {

    /**
     * Calculates the present value of the bond from a market quote, with an empty scenario.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param quote The quote for the bond in the market.
     * @return the present value.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double presentValueFromQuote(final Quote quote) {
        return presentValueFromQuote(quote, Scenario.empty());
    }

    /**
     * Calculates the present value of the bond from a price: the price with the accrued interest its price
     * convention adds.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @return the present value.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double presentValueFromPrice(final LocalDate tradeDate, final double price) {
        return presentValueFromQuote(Quote.ofPrice(price, tradeDate, getMarket()), Scenario.empty());
    }

    /**
     * Calculates the present value of the bond from a yield on its yield basis.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param yield The yield.
     * @return the present value.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double presentValueFromYield(final LocalDate tradeDate, final double yield) {
        return presentValueFromQuote(Quote.ofYield(yield, tradeDate, getMarket()), Scenario.empty());
    }

    /**
     * Calculates the present value of the bond from a z-spread to a zero-rate curve.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param zSpread The z-spread.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @return the present value.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double presentValueFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve) {
        final ZSpreadQuote quote = Quote.ofZSpread(zSpread, getMarket().getDiscountCurveSymbol(), tradeDate);
        return presentValueFromQuote(quote, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /**
     * Calculates the price of the bond from a market quote, with an empty scenario.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param quote The quote for the bond in the market.
     * @return the price.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double priceFromQuote(final Quote quote) {
        return priceFromQuote(quote, Scenario.empty());
    }

    /**
     * Calculates the price of the bond from a yield on its yield basis.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param yield The yield.
     * @param tradeDate The date the bond is traded.
     * @return the price.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double priceFromYield(final double yield, final LocalDate tradeDate) {
        return priceFromQuote(Quote.ofYield(yield, tradeDate, getMarket()), Scenario.empty());
    }

    /**
     * Analyzes the bond from a yield on its yield basis: the measures asked for.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param yield The yield.
     * @param measures The measures to compute.
     * @return the analysis.
     * @throws NullPointerException if {@code measures}, or a measure in it, is {@code null}.
     */
    default Analysis analyzeFromYield(final LocalDate tradeDate, final double yield,
            final Set<? extends Measure<?>> measures) {
        return analyze(Quote.ofYield(yield, tradeDate, getMarket()), measures, Scenario.empty());
    }

    /**
     * Calculates the price of the bond from a z-spread to a zero-rate curve.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param zSpread The z-spread.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @return the price.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double priceFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate).build();
        return priceFromQuote(quote, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /**
     * Analyzes the bond from a z-spread to a zero-rate curve: the measures asked for.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param zSpread The z-spread.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @param measures The measures to compute.
     * @return the analysis.
     * @throws NullPointerException if {@code measures}, or a measure in it, is {@code null}.
     */
    default Analysis analyzeFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final Set<? extends Measure<?>> measures) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate).build();
        return analyze(quote, measures, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /**
     * Calculates the yield of the bond from a market quote, with an empty scenario.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param quote The quote for the bond in the market.
     * @return the yield.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double yieldFromQuote(final Quote quote) {
        return yieldFromQuote(quote, Scenario.empty());
    }

    /**
     * Calculates the yield of the bond, on its yield basis, from a price.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @return the yield.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double yieldFromPrice(final LocalDate tradeDate, final double price) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate).setPrice(price).build();
        return yieldFromQuote(quote, Scenario.empty());
    }

    /**
     * Analyzes the bond from a price, with an empty scenario: the measures asked for.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @param measures The measures to compute.
     * @return the analysis.
     * @throws NullPointerException if {@code measures}, or a measure in it, is {@code null}.
     */
    default Analysis analyzeFromPrice(final LocalDate tradeDate, final double price,
            final Set<? extends Measure<?>> measures) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate).setPrice(price).build();
        return analyze(quote, measures, Scenario.empty());
    }

    /**
     * Calculates the z-spread of the bond to a zero-rate curve from a price.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @return the z-spread.
     * @throws MeasureException if the engine cannot compute it; its cause is the original exception.
     */
    default double zSpreadFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate).setPrice(price).build();
        return zSpreadFromQuote(quote, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /**
     * Analyzes the bond from a price, with a scenario holding a zero-rate curve: the measures asked for.
     *
     * This convenience is for a fixed rate bond that needs no market factor but those it is given: it calls the
     * facade with a scenario holding only the curve it is given, or an empty one. Its options are exercised by its
     * market's convention; for another, use {@link PricingEngine} with a context that sets it (F-001 design 22.2).
     *
     * @param tradeDate The date the bond is traded.
     * @param price The price.
     * @param zeroCurve The zero-rate curve the cash flows are discounted on.
     * @param measures The measures to compute.
     * @return the analysis.
     * @throws NullPointerException if {@code measures}, or a measure in it, is {@code null}.
     */
    default Analysis analyzeFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve,
            final Set<? extends Measure<?>> measures) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate).setPrice(price).build();
        return analyze(quote, measures, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /**
     * Calculates the accrued interest of the bond at a settlement date, with an empty scenario.
     *
     * @param settleDate The settlement date.
     * @return the accrued interest.
     * @throws MissingFactorException if the bond needs a market factor.
     */
    default double accruedInterest(final LocalDate settleDate) {
        return accruedInterest(settleDate, Scenario.empty());
    }
}
