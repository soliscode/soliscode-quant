/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Currency;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingTerms;
import com.soliscode.quant.pricing.TimeMeasure;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.terms.BondSettings;
import com.soliscode.quant.terms.BondTerms;
import com.soliscode.quant.terms.CashflowGenerator;
import com.soliscode.quant.terms.CouponTiming;
import com.soliscode.quant.terms.LegCashflows;
import com.soliscode.quant.terms.Maturity;
import com.soliscode.quant.terms.catalog.BondType;
import com.soliscode.quant.terms.catalog.TermsSetting;

/// A bond: a debt security that pays its holder interest and repays its principal. What it pays, and how it is quoted
/// and settled, are its [BondTerms], and this class adds the calculations (F-002 design section 9).
///
/// Build one with [#builder()], which holds the default market's conventions, with [#builder(BondType)] for a type of
/// a market, or with [#of(BondTerms)] from terms made another way. A bond is immutable. [#toBuilder()] starts another
/// one like it.
///
/// Each calculation takes a [Quote] and a [Scenario]. Beside it are two shorter forms: one with no scenario, for a
/// bond whose cash flows are known, and one that takes a [RatePath], for a bond whose coupons follow one index.
///
/// A method that takes a trade date settles on [#settleDate(LocalDate)], the bond's own settlement date. A quote made
/// without a settlement date has its market's, which differs for a bond with a settlement calendar of its own, or for
/// a trade before the first settle date.
public final class Bond extends AbstractInstrument<BondMarket> {

    private final BondTerms terms;
    private final LegCashflows cashflows;
    private final PricingTerms pricingTerms;
    private final @Nullable Builder settings;

    private Bond(final BondTerms termsArg, final @Nullable Builder settingsArg) {
        super(termsArg.market(), termsArg.settlementCalendar());
        this.terms = termsArg;
        this.cashflows = CashflowGenerator.generate(termsArg);
        this.pricingTerms = pricingTerms(termsArg, cashflows);
        this.settings = settingsArg;
    }

    private static PricingTerms pricingTerms(final BondTerms terms, final LegCashflows cashflows) {
        final BondMarket market = terms.market();
        final CashflowSchedule schedule = cashflows.schedule();
        final PricingTerms.Builder builder = PricingTerms.builder(schedule, market.getMarketConvention(),
                terms.priceConvention())
                .setOptions(terms.options())
                .setDefaultOptionConvention(market.getDefaultOptionConvention())
                .setYieldBasis(terms.yieldBasis().orElse(null))
                .setAccruedInterest(cashflows::accruedInterest)
                .setNotionalRepaid(terms.leg().principal().repaysNotional());
        if (cashflows.couponPeriods().isEmpty() && schedule.size() == 1
                && schedule.get(0) instanceof PrincipalPayment) {
            builder.setTimeMeasure(TimeMeasure.discountBond(terms.quasiCouponDates(),
                    market.getMarketConvention().getZeroCouponConvention()));
        } else if (cashflows.couponPeriods().isEmpty() && !terms.quasiCouponDates().isEmpty()) {
            // Repaid in several payments, it is no discount bond, but its final period is that of a zero.
            builder.setTimeMeasure(TimeMeasure.couponPeriods(terms.quasiCouponDates()));
        }
        cashflows.tail().ifPresent(builder::setPerpetualTail);
        cashflows.indexed().ifPresent(indexed -> builder.setExerciseScale(indexed::exerciseScale));
        terms.quotation().view(terms, cashflows).ifPresent(builder::setYieldView);
        return builder.build();
    }

    /// Returns the bond of terms made another way than by [#builder()].
    ///
    /// @param terms the terms. Without a yield basis, a yield can be asked for only on a basis that the quote or the
    ///              measure names.
    /// @return the bond.
    /// @throws NullPointerException if `terms` is `null`.
    /// @throws IllegalArgumentException naming the part of the terms that its quotation cannot be of.
    public static Bond of(final BondTerms terms) {
        return new Bond(Objects.requireNonNull(terms, "terms"), null);
    }

    /// Returns a builder that holds the conventions of the default bond market
    /// ([com.soliscode.quant.market.catalog.Markets#DEFAULT_BOND_MARKET]).
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder();
    }

    /// Returns a builder that holds the conventions of a type of bond. The caller gives the bond's dates, its rate, and
    /// whatever the type has no source for ([BondType#getUnsourced()]).
    ///
    /// @param type the type.
    /// @return a new builder.
    /// @throws NullPointerException if `type` is `null`.
    /// @throws IllegalArgumentException if the type makes a setting that its bonds do not have, naming it.
    public static Builder builder(final BondType type) {
        return new Builder(Objects.requireNonNull(type, "type"));
    }

    /// Returns a builder that holds this bond's settings, with those that were given still marked so. What was not
    /// given follows a later change, as a yield basis does the coupon's frequency, but for the offering price and
    /// yield, and the basis of interest at maturity, which stay this bond's. That of a bond made by [#of(BondTerms)]
    /// holds what [BondTerms#toBuilder()] does.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return settings != null ? settings.copy() : new Builder(terms);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: the facade (F-001 requirements R-33, design sections 10 and 22.2)
    // A method that takes a trade date settles on settleDate(tradeDate), the bond's own settlement date.
    // ----------------------------------------------------------------------------------------------------------------

    /// Calculates the present value of the bond from a market scenario: its value under the default model at a zero
    /// option-adjusted spread on its market's discount curve and volatility. A bond with no option whose exercise
    /// depends on rates is valued on the curve, at a zero z-spread, and needs no volatility (F-001 requirements R-16).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param scenario  The market scenario.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot value it; its cause is the original
    ///         exception (a
    ///         [com.soliscode.quant.model.MissingFactorException] for a missing curve or volatility, say).
    @Override
    public double presentValue(final LocalDate tradeDate, final Scenario scenario) {
        final OASQuote quote = new OASQuote(0.0, getMarket().getDiscountCurveSymbol(),
                getMarket().getVolatilitySymbol(), tradeDate, settleDate(tradeDate), getMarket());
        return analyze(quote, Set.of(Measures.PRESENT_VALUE), scenario).getDouble(Measures.PRESENT_VALUE);
    }

    /// Calculates the present value of the bond from a market quote ([Measures#PRESENT_VALUE]).
    ///
    /// @param quote    The quote for the bond in the market.
    /// @param scenario The market scenario.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot value it; its cause is the original
    ///         exception.
    @Override
    public double presentValueFromQuote(final Quote quote, final Scenario scenario) {
        return analyze(quote, Set.of(Measures.PRESENT_VALUE), scenario).getDouble(Measures.PRESENT_VALUE);
    }

    /// Calculates the price of the bond from a market quote ([Measures#PRICE]): a [PriceQuote] gives its
    /// own value, without the engine.
    ///
    /// @param quote    The quote for the bond in the market.
    /// @param scenario The market scenario.
    /// @return the price.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot price it; its cause is the original
    ///         exception.
    public double priceFromQuote(final Quote quote, final Scenario scenario) {
        if (quote instanceof PriceQuote) {
            return ownValue(quote, scenario);
        }
        return analyze(quote, Set.of(Measures.PRICE), scenario).getDouble(Measures.PRICE);
    }

    /// Calculates the yield of the bond from a market quote ([Measures#YIELD]), on its yield basis, with its
    /// options exercised by its market's convention: a yield to maturity, to call or to put as the convention says. A
    /// [YieldQuote] gives its own value, on whatever basis it names, and a [SpreadQuote] its benchmark's
    /// rate plus its spread, without the engine: the scenario needs only the benchmark.
    ///
    /// @param quote    The quote for the bond in the market.
    /// @param scenario The market scenario.
    /// @return the yield.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot solve it; its cause is the original
    ///         exception (a
    ///         `SolverException`, or an [IllegalArgumentException] where no cash flow remains after
    ///         settlement, #54).
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario lacks a [SpreadQuote]'s benchmark,
    ///         which is read without
    ///         the engine.
    public double yieldFromQuote(final Quote quote, final Scenario scenario) {
        if (quote instanceof YieldQuote) {
            return ownValue(quote, scenario);
        }
        if (quote instanceof SpreadQuote spreadQuote) {
            return spreadQuote.asYieldQuote(Objects.requireNonNull(scenario, "scenario")).getValue();
        }
        return analyze(quote, Set.of(Measures.YIELD), scenario).getDouble(Measures.YIELD);
    }

    /// Calculates the yield to worst of the bond from a market quote ([Measures#YIELD_TO_WORST]): the lowest
    /// yield over the redemptions its options allow (MSRB Rule G-15(a)(i)(A)(5); FINRA Regulatory Notice 08-52), on
    /// the basis a [YieldQuote] names, or else its yield basis. It is solved from the quote's present value with
    /// the yield to worst's solver settings, even from a yield quote.
    ///
    /// @param quote    The quote for the bond in the market.
    /// @param scenario The market scenario.
    /// @return the yield to worst.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot solve it; its cause is the original
    ///         exception.
    public double yieldToWorstFromQuote(final Quote quote, final Scenario scenario) {
        final Measure<Double> measure = quote instanceof YieldQuote yieldQuote && yieldQuote.getBasis().isPresent()
            ? Measures.yieldToWorst(yieldQuote.getBasis().get()) : Measures.YIELD_TO_WORST;
        return analyze(quote, Set.of(measure), scenario).getDouble(measure);
    }

    /// Calculates the z-spread of the bond from a market quote ([Measures#Z_SPREAD]), on the curve the quote
    /// names, or else its market's discount curve, with its options applied by its market's convention. A
    /// [ZSpreadQuote] gives its own value, without the engine.
    ///
    /// @param quote    The quote for the bond in the market.
    /// @param scenario The market scenario.
    /// @return the z-spread.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot solve it; its cause is the original
    ///         exception.
    public double zSpreadFromQuote(final Quote quote, final Scenario scenario) {
        if (quote instanceof ZSpreadQuote) {
            return ownValue(quote, scenario);
        }
        return analyze(quote, Set.of(Measures.Z_SPREAD), scenario).getDouble(Measures.Z_SPREAD);
    }

    /// Calculates the option-adjusted spread of the bond from a market quote ([Measures#OAS]) under the default
    /// model. A bond with no option whose exercise depends on rates is valued on the curve, so its OAS is its z-spread
    /// (F-007 requirements R-22, F-001 decision D-8). An [OASQuote] gives its own value, and so does a
    /// [ZSpreadQuote] for such a bond, without the engine.
    ///
    /// @param quote    The quote for the bond in the market.
    /// @param scenario The market scenario.
    /// @return the option-adjusted spread.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot solve it; its cause is the original
    ///         exception.
    public double oasFromQuote(final Quote quote, final Scenario scenario) {
        if (quote instanceof OASQuote) {
            return ownValue(quote, scenario);
        }
        if (quote instanceof ZSpreadQuote) {
            if (!hasRateDependentOptions(getOptionConvention())) {
                return ownValue(quote, scenario);
            }
        }
        return analyze(quote, Set.of(Measures.OAS), scenario).getDouble(Measures.OAS);
    }

    /// Returns a quote's own value, for the facade method of the variable it quotes, after refusing a `null` argument.
    private static double ownValue(final Quote quote, final Scenario scenario) {
        Objects.requireNonNull(scenario, "scenario");
        return quote.getValue();
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: for a bond that needs no market factor but a curve
    // ----------------------------------------------------------------------------------------------------------------

    /// Calculates the present value of the bond from a market quote, with an empty scenario.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param quote The quote for the bond in the market.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double presentValueFromQuote(final Quote quote) {
        return presentValueFromQuote(quote, Scenario.empty());
    }

    /// Calculates the present value of the bond from a price: the price with the accrued interest its price
    /// convention adds.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double presentValueFromPrice(final LocalDate tradeDate, final double price) {
        return presentValueFromQuote(new PriceQuote(price, tradeDate, settleDate(tradeDate), getMarket()),
                Scenario.empty());
    }

    /// Calculates the present value of the bond from a yield on its yield basis.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param yield The yield.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double presentValueFromYield(final LocalDate tradeDate, final double yield) {
        return presentValueFromQuote(new YieldQuote(yield, tradeDate, settleDate(tradeDate), getMarket()),
                Scenario.empty());
    }

    /// Calculates the present value of the bond from a z-spread to a zero-rate curve.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param zSpread The z-spread.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double presentValueFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return presentValueFromQuote(quote, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /// Calculates the price of the bond from a market quote, with an empty scenario.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param quote The quote for the bond in the market.
    /// @return the price.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double priceFromQuote(final Quote quote) {
        return priceFromQuote(quote, Scenario.empty());
    }

    /// Calculates the price of the bond from a yield on its yield basis.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param yield The yield.
    /// @param tradeDate The date the bond is traded.
    /// @return the price.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double priceFromYield(final double yield, final LocalDate tradeDate) {
        return priceFromQuote(new YieldQuote(yield, tradeDate, settleDate(tradeDate), getMarket()),
                Scenario.empty());
    }

    /// Analyzes the bond from a yield on its yield basis: the measures asked for.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param yield The yield.
    /// @param measures The measures to compute.
    /// @return the analysis.
    /// @throws NullPointerException if `measures`, or a measure in it, is `null`.
    public Analysis analyzeFromYield(final LocalDate tradeDate, final double yield,
            final Set<? extends Measure<?>> measures) {
        return analyze(new YieldQuote(yield, tradeDate, settleDate(tradeDate), getMarket()), measures,
                Scenario.empty());
    }

    /// Calculates the price of the bond from a z-spread to a zero-rate curve.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param zSpread The z-spread.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @return the price.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double priceFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return priceFromQuote(quote, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /// Analyzes the bond from a z-spread to a zero-rate curve: the measures asked for.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param zSpread The z-spread.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @param measures The measures to compute.
    /// @return the analysis.
    /// @throws NullPointerException if `measures`, or a measure in it, is `null`.
    public Analysis analyzeFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final Set<? extends Measure<?>> measures) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return analyze(quote, measures, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /// Calculates the yield of the bond from a market quote, with an empty scenario.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param quote The quote for the bond in the market.
    /// @return the yield.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double yieldFromQuote(final Quote quote) {
        return yieldFromQuote(quote, Scenario.empty());
    }

    /// Calculates the yield of the bond, on its yield basis, from a price.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @return the yield.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double yieldFromPrice(final LocalDate tradeDate, final double price) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).setPrice(price).build();
        return yieldFromQuote(quote, Scenario.empty());
    }

    /// Analyzes the bond from a price, with an empty scenario: the measures asked for.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @param measures The measures to compute.
    /// @return the analysis.
    /// @throws NullPointerException if `measures`, or a measure in it, is `null`.
    public Analysis analyzeFromPrice(final LocalDate tradeDate, final double price,
            final Set<? extends Measure<?>> measures) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).setPrice(price).build();
        return analyze(quote, measures, Scenario.empty());
    }

    /// Calculates the z-spread of the bond to a zero-rate curve from a price.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @return the z-spread.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double zSpreadFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).setPrice(price).build();
        return zSpreadFromQuote(quote, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /// Analyzes the bond from a price, with a scenario holding a zero-rate curve: the measures asked for.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @param measures The measures to compute.
    /// @return the analysis.
    /// @throws NullPointerException if `measures`, or a measure in it, is `null`.
    public Analysis analyzeFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve,
            final Set<? extends Measure<?>> measures) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).setPrice(price).build();
        return analyze(quote, measures, Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve));
    }

    /// Calculates the accrued interest of the bond at a settlement date, with an empty scenario.
    ///
    /// @param settleDate The settlement date.
    /// @return the accrued interest.
    /// @throws com.soliscode.quant.model.MissingFactorException if the bond needs a market factor.
    public double accruedInterest(final LocalDate settleDate) {
        return accruedInterest(settleDate, Scenario.empty());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: for a bond whose coupons follow one index
    // ----------------------------------------------------------------------------------------------------------------

    /// Returns the symbol of the index that the bond's coupons follow, under which a scenario holds its rates. A coupon
    /// of a caller's own may take one kind of rate path alone, its symbol's value class, and the methods below refuse
    /// another.
    ///
    /// @return the symbol.
    /// @throws IllegalStateException if the bond has no index, or more than one.
    public Symbol<RatePath> getIndexRateSymbol() {
        final List<Symbol<?>> symbols = indexSymbols();
        if (symbols.size() != 1) {
            throw new IllegalStateException("the bond has " + symbols.size() + " index rates, not one: " + symbols);
        }
        return ratePath(symbols.getFirst());
    }

    /// Calculates the present value of the bond from a market quote.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param quote The quote for the bond in the market.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double presentValueFromQuote(final Quote quote, final RatePath indexRatePath) {
        return presentValueFromQuote(quote, index(indexRatePath));
    }

    /// Calculates the present value of the bond from a price.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double presentValueFromPrice(final LocalDate tradeDate, final double price, final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return presentValueFromQuote(quote, index(indexRatePath));
    }

    /// Calculates the present value of the bond from a yield on its yield basis.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param yield The yield.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double presentValueFromYield(final LocalDate tradeDate, final double yield, final RatePath indexRatePath) {
        final YieldQuote quote = YieldQuote.builder(this).setYield(yield).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return presentValueFromQuote(quote, index(indexRatePath));
    }

    /// Calculates the present value of the bond from a z-spread to a zero-rate curve.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param zSpread The z-spread.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double presentValueFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final RatePath indexRatePath) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return presentValueFromQuote(quote, indexAndCurve(indexRatePath, zeroCurve));
    }

    /// Calculates the price of the bond from a market quote.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param quote The quote for the bond in the market.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the price.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double priceFromQuote(final Quote quote, final RatePath indexRatePath) {
        return priceFromQuote(quote, index(indexRatePath));
    }

    /// Calculates the price of the bond from a yield on its yield basis.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param yield The yield.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the price.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double priceFromYield(final LocalDate tradeDate, final double yield, final RatePath indexRatePath) {
        final YieldQuote quote = YieldQuote.builder(this).setYield(yield).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return priceFromQuote(quote, index(indexRatePath));
    }

    /// Analyzes the bond from a yield on its yield basis: the measures asked for.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param yield The yield.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @param measures The measures to compute.
    /// @return the analysis.
    /// @throws NullPointerException if `measures`, or a measure in it, is `null`.
    public Analysis analyzeFromYield(final LocalDate tradeDate, final double yield, final RatePath indexRatePath,
            final Set<? extends Measure<?>> measures) {
        final YieldQuote quote = YieldQuote.builder(this).setYield(yield).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return analyze(quote, measures, index(indexRatePath));
    }

    /// Calculates the price of the bond from a z-spread to a zero-rate curve.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param zSpread The z-spread.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the price.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double priceFromZSpread(final LocalDate tradeDate, final double zSpread, final ZeroRateCurve zeroCurve,
            final RatePath indexRatePath) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return priceFromQuote(quote, indexAndCurve(indexRatePath, zeroCurve));
    }

    /// Analyzes the bond from a z-spread to a zero-rate curve: the measures asked for.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param zSpread The z-spread.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @param measures The measures to compute.
    /// @return the analysis.
    /// @throws NullPointerException if `measures`, or a measure in it, is `null`.
    public Analysis analyzeFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final RatePath indexRatePath, final Set<? extends Measure<?>> measures) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return analyze(quote, measures, indexAndCurve(indexRatePath, zeroCurve));
    }

    /// Calculates the yield of the bond from a market quote.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param quote The quote for the bond in the market.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the yield.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double yieldFromQuote(final Quote quote, final RatePath indexRatePath) {
        return yieldFromQuote(quote, index(indexRatePath));
    }

    /// Calculates the yield of the bond, on its yield basis, from a price.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the yield.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double yieldFromPrice(final LocalDate tradeDate, final double price, final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return yieldFromQuote(quote, index(indexRatePath));
    }

    /// Analyzes the bond from a price: the measures asked for.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @param measures The measures to compute.
    /// @return the analysis.
    /// @throws NullPointerException if `measures`, or a measure in it, is `null`.
    public Analysis analyzeFromPrice(final LocalDate tradeDate, final double price, final RatePath indexRatePath,
            final Set<? extends Measure<?>> measures) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return analyze(quote, measures, index(indexRatePath));
    }

    /// Calculates the z-spread of the bond to a zero-rate curve from a price.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @return the z-spread.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot compute it; its cause is the original
    ///         exception.
    public double zSpreadFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve,
            final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return zSpreadFromQuote(quote, indexAndCurve(indexRatePath, zeroCurve));
    }

    /// Analyzes the bond from a price, with a scenario holding a zero-rate curve: the measures asked for.
    ///
    /// The scenario holds only what the method is given. The options are exercised by the market's convention; for
    /// another, use [com.soliscode.quant.pricing.PricingEngine] with a context that sets it (F-001 design 22.2).
    ///
    /// @param tradeDate The date the bond is traded.
    /// @param price The price.
    /// @param zeroCurve The zero-rate curve the cash flows are discounted on.
    /// @param indexRatePath The rates used to calculate coupon payments.
    /// @param measures The measures to compute.
    /// @return the analysis.
    /// @throws NullPointerException if `measures`, or a measure in it, is `null`.
    public Analysis analyzeFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve,
            final RatePath indexRatePath, final Set<? extends Measure<?>> measures) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate)
                .setSettleDate(settleDate(tradeDate)).build();
        return analyze(quote, measures, indexAndCurve(indexRatePath, zeroCurve));
    }

    private List<Symbol<?>> indexSymbols() {
        return cashflows.schedule().stream().flatMap(cashflow -> cashflow.getScenarioSymbols().stream())
                .filter(symbol -> RatePath.class.isAssignableFrom(symbol.getValueClass())).distinct().toList();
    }

    @SuppressWarnings("unchecked")
    private static Symbol<RatePath> ratePath(final Symbol<?> symbol) {
        return (Symbol<RatePath>) symbol;
    }

    /// The scenario holding the index's rate path.
    private Scenario index(final RatePath indexRatePath) {
        return Scenario.of(indexSymbol(indexRatePath), indexRatePath);
    }

    /// The scenario holding the index's rate path and the market's discount curve.
    private Scenario indexAndCurve(final RatePath indexRatePath, final ZeroRateCurve zeroCurve) {
        return Scenario.builder()
            .addFactor(indexSymbol(indexRatePath), indexRatePath)
            .addFactor(getMarket().getDiscountCurveSymbol(), zeroCurve)
            .build();
    }

    private Symbol<RatePath> indexSymbol(final RatePath indexRatePath) {
        Objects.requireNonNull(indexRatePath, "indexRatePath");
        final List<Symbol<?>> symbols = indexSymbols();
        if (symbols.size() != 1) {
            throw new IllegalArgumentException("indexRatePath: the bond has " + symbols.size()
                    + " index rates, not one: " + symbols);
        }
        final Symbol<?> symbol = symbols.getFirst();
        if (!symbol.getValueClass().isInstance(indexRatePath)) {
            throw new IllegalArgumentException("indexRatePath: the bond's index rate " + symbol + " takes a "
                    + symbol.getValueClass().getSimpleName() + ", not a " + indexRatePath.getClass().getSimpleName());
        }
        return ratePath(symbol);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: on a date
    // ----------------------------------------------------------------------------------------------------------------

    /// Returns the settlement date of a trade: the market's number of business days after it, on the bond's settlement
    /// calendar. A trade before the first settle date settles on that date.
    ///
    /// @param tradeDate the trade date.
    /// @return the settlement date.
    @Override
    public LocalDate settleDate(final LocalDate tradeDate) {
        return tradeDate.isBefore(getFirstSettleDate()) ? getFirstSettleDate()
                : getCalendar().plusBusinessDays(tradeDate, getMarket().getSettleDelay(tradeDate));
    }

    /// Calculates the accrued interest on a settlement date; 0 for a bond with no coupon. From a coupon's ex-coupon
    /// date it is the interest accrued less the coupon, a negative amount, unless the coupon's
    /// [com.soliscode.quant.terms.ExCouponRule] makes it 0.
    ///
    /// @param settleDate the settlement date.
    /// @param scenario   the market scenario.
    /// @return the accrued interest the buyer pays the seller; where it is negative, the seller pays the buyer.
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario lacks a market factor the coupons need.
    public double accruedInterest(final LocalDate settleDate, final Scenario scenario) {
        return cashflows.accruedInterest(settleDate, scenario);
    }

    /// Returns the notional outstanding on a settlement date: the original notional less the principal payments
    /// scheduled before the date, each judged by its scheduled date and not its payment date. On the date of a
    /// principal payment it is the notional before that payment, and after the maturity it is zero. That of a bond
    /// whose payments follow an index is the real notional, before the index.
    ///
    /// @param settleDate the settlement date.
    /// @param scenario   the market scenario.
    /// @return the notional.
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario lacks a market factor the payments
    ///         need.
    public double notional(final LocalDate settleDate, final Scenario scenario) {
        return pricingTerms.notional(settleDate, scenario);
    }

    /// Calculates the years from a settlement date to the maturity, on the day count of the yield basis.
    ///
    /// @param settleDate the settlement date.
    /// @return the number of years.
    /// @throws IllegalStateException if the bond has no yield basis.
    public double maturityInYears(final LocalDate settleDate) {
        return getYieldBasis().getDayCount().yearFraction(settleDate, getMaturityDate());
    }

    /// Calculates the compound accreted value of a bond with no coupon: the original notional discounted from the
    /// maturity to a date at the offering yield, compounded twice a year. For a bond whose payments follow an index
    /// both are real, and the value times the index ratio of the date is money.
    ///
    /// @param accretionDate the date.
    /// @return the compound accreted value.
    /// @throws IllegalStateException if the bond has a coupon, an offering yield that is not known, or no yield basis.
    public double compoundAccretedValue(final LocalDate accretionDate) {
        if (!cashflows.couponPeriods().isEmpty()) {
            throw new IllegalStateException("only a bond with no coupon has a compound accreted value");
        }
        return getOriginalNotional() / Math.pow(1 + (getOfferingYield() / 2), maturityInYears(accretionDate) * 2);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Accessors
    // ----------------------------------------------------------------------------------------------------------------

    /// Returns the currency of the bond's leg, which is its market's unless the leg was given whole with another.
    ///
    /// @return the currency.
    @Override
    public Currency getCurrency() {
        return terms.leg().currency();
    }

    /// Returns the bond's terms.
    ///
    /// @return the terms.
    public BondTerms getTerms() {
        return terms;
    }

    /// Returns the terms the engine prices the bond by.
    ///
    /// @return the pricing terms.
    @Override
    public PricingTerms getPricingTerms() {
        return pricingTerms;
    }

    /// Returns the cash flows from the start to the maturity. They leave out what an option's exercise would change.
    /// Those of a perpetual bond run to 1 January 2190 or later, and [PricingTerms#getPerpetualTail()] says which
    /// repeat after them.
    ///
    /// @return the cash flows.
    public CashflowSchedule getCashflows() {
        return cashflows.schedule();
    }

    /// Returns the dates of the coupon periods that a bond with no coupon would have, where its market measures the
    /// yield of a zero in them ([BondTerms#quasiCouponDates()]).
    ///
    /// @return the dates, in order; empty for a bond with a coupon or in another market.
    public List<LocalDate> getPeriodDates() {
        return terms.quasiCouponDates();
    }

    /// Returns the first date the bond can settle on, which its interest accrues from.
    ///
    /// @return the date.
    public LocalDate getFirstSettleDate() {
        return terms.leg().startDate();
    }

    /// Returns whether the bond is perpetual: whether it has no maturity.
    ///
    /// @return `true` if it is, and [#getMaturityDate()] then throws.
    public boolean isPerpetual() {
        return terms.leg().maturity() instanceof Maturity.Perpetual;
    }

    /// Returns the maturity: the date of the last principal payment, before any adjustment to a business day.
    ///
    /// @return the date.
    /// @throws IllegalStateException if the bond is perpetual ([#isPerpetual()]).
    public LocalDate getMaturityDate() {
        if (terms.leg().maturity() instanceof Maturity.Dated maturity) {
            return maturity.date();
        }
        throw new IllegalStateException("a perpetual bond has no maturity");
    }

    /// Returns the price the bond was first sold at.
    ///
    /// @return the price, for the original notional.
    public double getOfferingPrice() {
        return terms.offering().price();
    }

    /// Returns the yield the bond was first sold at.
    ///
    /// @return the yield, as a decimal: 0.05 is 5%.
    /// @throws IllegalStateException if it is not known: the bond was given a leg or terms, and no offering yield.
    public double getOfferingYield() {
        return terms.offering().yield().orElseThrow(() -> new IllegalStateException("the bond's offering yield is not "
                + "known"));
    }

    /// Returns the notional at the start, which prices are for.
    ///
    /// @return the original notional.
    public double getOriginalNotional() {
        return terms.leg().notional();
    }

    /// Returns the basis of the bond's yield.
    ///
    /// @return the basis.
    /// @throws IllegalStateException if the bond was made of terms without one.
    public InterestRateBasis getYieldBasis() {
        return terms.yieldBasis().orElseThrow(() -> new IllegalStateException("the bond's terms have no yield basis"));
    }

    /// Returns whether the bond's price leaves out the accrued interest.
    ///
    /// @return the price convention.
    public PriceConvention getPriceConvention() {
        return terms.priceConvention();
    }

    /// Returns the options embedded in the bond.
    ///
    /// @return the options, unmodifiable.
    public List<EmbeddedOption> getOptions() {
        return terms.options();
    }

    /// Returns whether the bond has embedded options. The models that choose between the lattice and the curve do not
    /// read it: they read whether an option's exercise depends on rates
    /// ([#hasRateDependentOptions(OptionConvention)]).
    ///
    /// @return `true` if it has.
    public boolean hasOptions() {
        return !terms.options().isEmpty();
    }

    /// Returns whether the bond has an embedded option whose exercise depends on rates under an option convention
    /// (F-007 requirements R-21): one that the walks consider under it, that is not defeased, and whose exercise under
    /// the strategy it gives depends on the bond's value. Under the default model such a bond is valued on the OAS rate
    /// lattice. Any other is valued on the discount curve and needs no volatility (F-001 requirements R-16). There is
    /// no trade date here, so an option that has expired by one is counted.
    ///
    /// @param convention the option convention.
    /// @return `true` if it has one.
    /// @throws NullPointerException if `convention` is `null`.
    public boolean hasRateDependentOptions(final OptionConvention convention) {
        return pricingTerms.hasRateDependentOptions(convention);
    }

    /// Returns the convention that decides which of the bond's options are exercised by default: its market's. It
    /// decides what kind of yield the facade gives: to maturity, to call or to worst. To price under another, set it in
    /// the pricing context and call [com.soliscode.quant.pricing.PricingEngine] (F-001 requirements R-07).
    ///
    /// @return the option convention.
    /// @see com.soliscode.quant.option.OptionConventions
    public OptionConvention getOptionConvention() {
        return getMarket().getDefaultOptionConvention();
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Builder
    // ----------------------------------------------------------------------------------------------------------------

    /// A builder of [Bond]. Its settings are those of [BondSettings]. It needs a start date, a maturity, and a coupon
    /// rate, a rate of interest at maturity or an offering yield, or else a leg given whole.
    public static final class Builder extends BondSettings<Builder>
            implements Instrument.Builder<Builder, BondMarket, Bond> {

        private final @Nullable BondType type;

        private Builder() {
            this.type = null;
        }

        private Builder(final BondType typeArg) {
            this.type = typeArg;
            typeArg.applyTo(this);
            clearGivenSettings(typeArg.getCouponTiming());
        }

        private Builder(final BondTerms terms) {
            this.type = null;
            setTerms(terms);
        }

        private Builder(final Builder other) {
            super(other);
            this.type = other.type;
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            return new Builder(this);
        }

        /// Builds the bond.
        ///
        /// @return the bond.
        /// @throws IncompleteBuilderException naming a setting that is needed and was not made.
        /// @throws IllegalArgumentException naming settings that do not go together, a convention that the bond's type
        ///         has no source for and the caller did not set, or a part that [Bond#of(BondTerms)] refuses.
        @Override
        public Bond build() {
            if (type != null) {
                checkType(type);
            }
            final BondTerms terms = buildTerms();
            final Builder kept = copy();
            kept.keepResolved(terms);
            return new Bond(terms, kept);
        }

        private void checkType(final BondType bondType) {
            final Set<String> given = new HashSet<>(getGivenSettings());
            if (getLeg().isEmpty() && !getPaymentCalendar().equals(getHolidayCalendar())) {
                // The market's default as the holiday calendar leaves the payments on the market's payment calendar.
                given.remove("holidayCalendar");
            }
            final List<TermsSetting> missing = bondType.getUnsourced().stream()
                    .filter(setting -> !setting.isAnsweredBy(given, bondType.getCouponTiming())).sorted().toList();
            if (!missing.isEmpty()) {
                throw new IllegalArgumentException(bondType + " has no source for " + missing + ": set them");
            }
            if (getLeg().isEmpty()) {
                final CouponTiming timing = bondType.getCouponTiming();
                checkRate(bondType, "couponRate", getAnnualRate(), timing == CouponTiming.PERIODIC);
                checkRate(bondType, "interestAtMaturity", getInterestAtMaturity(),
                        timing == CouponTiming.AT_MATURITY);
                checkSettings(timing);
            }
        }

        private static void checkRate(final BondType bondType, final String name, final Optional<Double> rate,
                final boolean needed) {
            if (needed && rate.isEmpty()) {
                throw new IncompleteBuilderException(name + " is required for a bond of " + bondType);
            }
            if (!needed && rate.isPresent()) {
                throw new IllegalArgumentException(name + " cannot be set for a bond of " + bondType
                        + ", which pays its interest another way");
            }
        }
    }
}
