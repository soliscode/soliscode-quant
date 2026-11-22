/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.calc.BondAnalysis;
import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.calc.CashflowOASCalculations;
import com.soliscode.quant.calc.CashflowYieldToWorstCalculations;
import com.soliscode.quant.calc.CashflowZSpreadCalculations;
import com.soliscode.quant.calc.OASAnalysis;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.calc.ZSpreadAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.pricing.Priceable;
import com.soliscode.quant.pricing.PricingTerms;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * The implementation base class for instrument classes that implement the {@link Bond} interface.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractBond extends AbstractInstrument<BondMarket> implements Bond, Priceable {

    private final LocalDate firstSettleDate;
    private final LocalDate maturityDate;
    private final InterestRateBasis yieldBasis;
    private final double originalNotional;
    private final double offeringYield;
    private final double offeringPrice;
    private final PriceConvention priceConvention;

    /**
     * The fields constructor for {@code AbstractBond}. This will be called by subclasses of AbstractBond.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDateArg    Date the bond can settle after issuance.
     * @param maturityDateArg       Date the bond matures and the final principal payment is made.
     * @param calendar              Calendar used to define the business days for the market.
     * @param yieldBasisArg         Basis used for computing the yield.
     * @param originalNotionalArg   The original notional amount for the bond.
     * @param offeringYieldArg      Yield of the bond based upon it's offering price.
     * @param offeringPriceArg      Price at offering.
     * @param priceConventionArg    The convention used to quote the price of the bond.
     */
    protected AbstractBond(final BondMarket market, final LocalDate firstSettleDateArg, final LocalDate maturityDateArg,
                final Calendar calendar, final InterestRateBasis yieldBasisArg,
                final double originalNotionalArg, final double offeringYieldArg, final double offeringPriceArg,
                final PriceConvention priceConventionArg) {
        super(market, calendar);
        this.firstSettleDate = firstSettleDateArg;
        this.maturityDate = maturityDateArg;
        this.yieldBasis = yieldBasisArg;
        this.originalNotional = originalNotionalArg;
        this.offeringYield = offeringYieldArg;
        this.offeringPrice = offeringPriceArg;
        this.priceConvention = priceConventionArg;
    }

    /**
     * Copy constructor. All subclasses are immutable, so this constructor will be sued to create copies
     * of objects with certain fields overridden.
     * @param other An instance to copy.
     */
    protected AbstractBond(final AbstractBond other) {
        super(other);
        this.firstSettleDate = other.firstSettleDate;
        this.maturityDate = other.maturityDate;
        this.yieldBasis = other.yieldBasis;
        this.originalNotional = other.originalNotional;
        this.offeringYield = other.offeringYield;
        this.offeringPrice = other.offeringPrice;
        this.priceConvention = other.priceConvention;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double presentValue(final LocalDate tradeDate, final Scenario scenario) {
        if (hasRateDependentOptions()) {
            return presentValueFromOAS(Quote.ofOAS(0.0, tradeDate, getMarket()), scenario);
        } else {
            return presentValueFromZSpread(Quote.ofZSpread(0.0, tradeDate, getMarket()), scenario);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double presentValueFromQuote(final Quote quote, final Scenario scenario) {
        Preconditions.notNull(quote, scenario);
        return switch (quote) {
            case PriceQuote priceQuote ->
                presentValueFromPrice(priceQuote, scenario);
            case YieldQuote yieldQuote ->
                presentValueFromYield(yieldQuote, scenario);
            case SpreadQuote spreadQuote ->
                presentValueFromYield(spreadQuote.asYieldQuote(scenario), scenario);
            case ZSpreadQuote zSpreadQuote ->
                presentValueFromZSpread(zSpreadQuote, scenario);
            case OASQuote oasQuote -> {
                if (hasRateDependentOptions()) {
                    yield presentValueFromOAS(oasQuote, scenario);
                } else {
                    yield presentValueFromZSpread(oasQuote.asZSpreadQuote(), scenario);
                }
            }
        };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double presentValueFromPrice(final PriceQuote quote, final Scenario scenario) {
        final double accrued = accruedInterest(quote.getSettleDate(), scenario);
        return getPriceConvention().presentValueFromPrice(quote.getValue(), accrued);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double presentValueFromZSpread(final ZSpreadQuote quote, final Scenario scenario) {
        ZeroRateCurve zeroCurve = scenario.requireFactor(quote.getDiscountCurveSymbol());
        return CashflowZSpreadCalculations.presentValueFromZSpread(getCashflows(), quote.getTradeDate(),
                quote.getSettleDate(),
                quote.getValue(), zeroCurve, getOptions(), getOptionConvention(), scenario);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public double presentValueFromOAS(final OASQuote quote, final Scenario scenario) {
        RateLattice lattice = getLatticeFromScenario(quote, scenario);
        return CashflowOASCalculations.presentValueFromOAS(getCashflows(), quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), lattice, getOptions(), getOptionConvention(), scenario);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double priceFromQuote(final Quote quote, final Scenario scenario) {
        Preconditions.notNull(quote, scenario);
        return switch (quote) {
            case PriceQuote priceQuote ->
                quote.getValue();
            case YieldQuote yieldQuote ->
                priceFromYield(yieldQuote, scenario);
            case SpreadQuote spreadQuote ->
                priceFromYield(spreadQuote.asYieldQuote(scenario), scenario);
            case ZSpreadQuote zSpreadQuote ->
                priceFromZSpread(zSpreadQuote, scenario);
            case OASQuote oasQuote -> {
                if (hasRateDependentOptions()) {
                    yield priceFromOAS(oasQuote, scenario);
                } else {
                    yield priceFromZSpread(oasQuote.asZSpreadQuote(), scenario);
                }
            }
        };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public BondAnalysis priceAnalysisFromQuote(final Quote quote, final Scenario scenario) {
        Preconditions.notNull(quote, scenario);
        switch (quote) {
            case PriceQuote priceQuote -> {
                return yieldAnalysisFromPrice(priceQuote, scenario);
            }
            case YieldQuote yieldQuote -> {
                return priceAnalysisFromYield(yieldQuote, scenario);
            }
            case SpreadQuote spreadQuote -> {
                return priceAnalysisFromYield(spreadQuote.asYieldQuote(scenario), scenario);
            }
            case ZSpreadQuote zSpreadQuote -> {
                return priceAnalysisFromZSpread(zSpreadQuote, scenario);
            }
            case OASQuote oasQuote -> {
                if (hasRateDependentOptions()) {
                    return priceAnalysisFromOAS(oasQuote, scenario);
                } else {
                    return priceAnalysisFromZSpread(oasQuote.asZSpreadQuote(), scenario);
                }
            }
        }
    }

    /**
     * Calculated the price from the present value at the settlement date and the market scenario.
     *
     * @param tradeDate the date the bond would trade.
     * @param settleDate the date the bond would settle.
     * @param presentValue the present value of the bond at the settlement date.
     * @param scenario The market scenario.
     * @return the price of the bond.
     */
    protected double priceFromPresentValue(final LocalDate tradeDate, final LocalDate settleDate,
            final double presentValue, final Scenario scenario) {
        return getPriceConvention().priceFromPresentValue(presentValue, accruedInterest(settleDate, scenario));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double priceFromZSpread(final ZSpreadQuote quote, final Scenario scenario) {
        ZeroRateCurve zeroCurve = scenario.requireFactor(quote.getDiscountCurveSymbol());
        return CashflowZSpreadCalculations.priceFromZSpread(getCashflows(), quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), zeroCurve, getOptions(), getOptionConvention(), scenario, getPriceConvention());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ZSpreadAnalysis priceAnalysisFromZSpread(final ZSpreadQuote quote, final Scenario scenario) {
        ZeroRateCurve zeroCurve = scenario.requireFactor(quote.getDiscountCurveSymbol());
        return CashflowZSpreadCalculations.priceAnalysisFromZSpread(getCashflows(), quote.getTradeDate(),
                quote.getSettleDate(), quote.getValue(), zeroCurve, getOptions(), getOptionConvention(), scenario,
                getPriceConvention());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double priceFromOAS(final OASQuote quote, final Scenario scenario) {
        final RateLattice lattice = getLatticeFromScenario(quote, scenario);
        return CashflowOASCalculations.priceFromOAS(getCashflows(), quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), lattice, getOptions(), getOptionConvention(), scenario, getPriceConvention());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OASAnalysis priceAnalysisFromOAS(final OASQuote quote, final Scenario scenario) {
        final RateLattice lattice = getLatticeFromScenario(quote, scenario);
        return CashflowOASCalculations.priceAnalysisFromOAS(getCashflows(), quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), lattice, getOptions(), getOptionConvention(), scenario, getPriceConvention());
    }


    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double yieldFromQuote(final Quote quote, final Scenario scenario) {
        Preconditions.notNull(quote, scenario);
        return switch (quote) {
            case PriceQuote priceQuote ->
                yieldFromPrice(priceQuote, scenario);
            case YieldQuote yieldQuote ->
                quote.getValue();
            case SpreadQuote spreadQuote ->
                spreadQuote.asYieldQuote(scenario).getValue();
            case ZSpreadQuote zSpreadQuote -> {
                double price = priceFromZSpread(zSpreadQuote, scenario);
                yield yieldFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case OASQuote oasQuote -> {
                if (hasRateDependentOptions()) {
                    double price = priceFromOAS(oasQuote, scenario);
                    yield yieldFromPrice(Quote.ofPriceLike(quote, price), scenario);
                } else {
                    double price = priceFromZSpread(oasQuote.asZSpreadQuote(), scenario);
                    yield yieldFromPrice(Quote.ofPriceLike(quote, price), scenario);
                }
            }
        };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public YieldAnalysis yieldAnalysisFromQuote(final Quote quote, final Scenario scenario) {
        Preconditions.notNull(quote, scenario);
        return switch (quote) {
            case PriceQuote priceQuote ->
                yieldAnalysisFromPrice(priceQuote, scenario);
            case YieldQuote yieldQuote ->
                priceAnalysisFromYield(yieldQuote, scenario);
            case SpreadQuote spreadQuote ->
                priceAnalysisFromYield(spreadQuote.asYieldQuote(scenario), scenario);
            case ZSpreadQuote zSpreadQuote -> {
                double price = priceFromZSpread(zSpreadQuote, scenario);
                yield yieldAnalysisFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case OASQuote oasQuote -> {
                if (hasRateDependentOptions()) {
                    double price = priceFromOAS(oasQuote, scenario);
                    yield yieldAnalysisFromPrice(Quote.ofPriceLike(quote, price), scenario);
                } else {
                    double price = priceFromZSpread(oasQuote.asZSpreadQuote(), scenario);
                    yield yieldAnalysisFromPrice(Quote.ofPriceLike(quote, price), scenario);
                }
            }
        };
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield to Worst
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     * The bond's cash flows are priced to each redemption by the cash-flow present value, discounted to the date the
     * market convention chooses (F-006 design section 12.4).
     */
    @Override
    public double priceFromYieldToWorst(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldToWorstCalculations.priceFromYieldToWorst(getCashflows(), quote.getValue(),
                yieldBasisOf(quote), quote.getTradeDate(), quote.getSettleDate(), getPriceConvention(), getOptions(),
                scenario, discountTo());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public YieldAnalysis priceAnalysisFromYieldToWorst(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldToWorstCalculations.priceFromYieldToWorstAnalysis(getCashflows(), quote.getValue(),
                yieldBasisOf(quote), quote.getTradeDate(), quote.getSettleDate(), getPriceConvention(), getOptions(),
                scenario, discountTo());
    }

    /**
     * {@inheritDoc}
     * The yield is solved, where it must be, with the market convention's solver configuration, and the closed-form
     * yield of one payment left is bounded by it; a convention that sets none solves with the default and bounds no
     * closed form (F-006 design 10.4).
     */
    @Override
    public double yieldToWorstFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldToWorstFromPrice(quote, scenario, config))
                .orElseGet(() -> CashflowYieldToWorstCalculations.yieldToWorstFromPrice(getCashflows(),
                        quote.getValue(), getYieldBasis(), quote.getTradeDate(), quote.getSettleDate(),
                        getPriceConvention(), getOptions(), scenario, discountTo()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double yieldToWorstFromPrice(final PriceQuote quote, final Scenario scenario,
            final SolverConfig solverConfig) {
        return CashflowYieldToWorstCalculations.yieldToWorstFromPrice(getCashflows(), quote.getValue(),
                getYieldBasis(), quote.getTradeDate(), quote.getSettleDate(), getPriceConvention(), getOptions(),
                scenario, solverConfig, discountTo());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double yieldToWorstFromPrice(final PriceQuote quote, final InterestRateBasis basis,
            final Scenario scenario) {
        final InterestRateBasis given = Objects.requireNonNull(basis, "basis");
        return marketYieldSolverConfig()
                .map(config -> CashflowYieldToWorstCalculations.yieldToWorstFromPrice(getCashflows(),
                        quote.getValue(), given, quote.getTradeDate(), quote.getSettleDate(), getPriceConvention(),
                        getOptions(), scenario, config, discountTo()))
                .orElseGet(() -> CashflowYieldToWorstCalculations.yieldToWorstFromPrice(getCashflows(),
                        quote.getValue(), given, quote.getTradeDate(), quote.getSettleDate(), getPriceConvention(),
                        getOptions(), scenario, discountTo()));
    }

    /**
     * {@inheritDoc}
     * The yield is solved, where it must be, with the market convention's solver configuration, and the closed-form
     * yield of one payment left is bounded by it; a convention that sets none solves with the default and bounds no
     * closed form (F-006 design 10.4).
     */
    @Override
    public YieldAnalysis yieldToWorstAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldToWorstAnalysisFromPrice(quote, scenario, config))
                .orElseGet(() -> CashflowYieldToWorstCalculations.yieldToWorstFromPriceAnalysis(getCashflows(),
                        quote.getValue(), getYieldBasis(), quote.getTradeDate(), quote.getSettleDate(),
                        getPriceConvention(), getOptions(), scenario, discountTo()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public YieldAnalysis yieldToWorstAnalysisFromPrice(final PriceQuote quote, final Scenario scenario,
            final SolverConfig solverConfig) {
        return CashflowYieldToWorstCalculations.yieldToWorstFromPriceAnalysis(getCashflows(), quote.getValue(),
                getYieldBasis(), quote.getTradeDate(), quote.getSettleDate(), getPriceConvention(), getOptions(),
                scenario, solverConfig, discountTo());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Z-Spread
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double zSpreadFromQuote(final Quote quote, final Scenario scenario) {
        Preconditions.notNull(quote, scenario);
        return switch (quote) {
            case PriceQuote priceQuote ->
                zSpreadFromPrice(priceQuote, scenario);
            case YieldQuote yieldQuote -> {
                double price = priceFromYield(yieldQuote, scenario);
                yield zSpreadFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case SpreadQuote spreadQuote -> {
                double price = priceFromYield(spreadQuote.asYieldQuote(scenario), scenario);
                yield zSpreadFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case ZSpreadQuote zSpreadQuote ->
                quote.getValue();
            case OASQuote oasQuote -> {
                if (hasRateDependentOptions()) {
                    double price = priceFromOAS(oasQuote, scenario);
                    yield zSpreadFromPrice(Quote.ofPriceLike(quote, price), oasQuote.getDiscountCurveSymbol(),
                            scenario);
                } else {
                    double price = priceFromZSpread(oasQuote.asZSpreadQuote(), scenario);
                    yield zSpreadFromPrice(Quote.ofPriceLike(quote, price), oasQuote.getDiscountCurveSymbol(),
                            scenario);
                }
            }
        };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ZSpreadAnalysis zSpreadAnalysisFromQuote(final Quote quote, final Scenario scenario) {
        Preconditions.notNull(quote, scenario);
        return switch (quote) {
            case PriceQuote priceQuote ->
                zSpreadAnalysisFromPrice(priceQuote, scenario);
            case YieldQuote yieldQuote -> {
                double price = priceFromYield(yieldQuote, scenario);
                yield zSpreadAnalysisFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case SpreadQuote spreadQuote -> {
                double price = priceFromYield(spreadQuote.asYieldQuote(scenario), scenario);
                yield zSpreadAnalysisFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case ZSpreadQuote zSpreadQuote -> {
                double price = priceFromZSpread(zSpreadQuote, scenario);
                yield zSpreadAnalysisFromPrice(Quote.ofPriceLike(quote, price), zSpreadQuote.getDiscountCurveSymbol(),
                        scenario);
            }
            case OASQuote oasQuote -> {
                if (hasRateDependentOptions()) {
                    double price = priceFromOAS(oasQuote, scenario);
                    yield zSpreadAnalysisFromPrice(Quote.ofPriceLike(quote, price), oasQuote.getDiscountCurveSymbol(),
                            scenario);
                } else {
                    double price = priceFromZSpread(oasQuote.asZSpreadQuote(), scenario);
                    yield zSpreadAnalysisFromPrice(Quote.ofPriceLike(quote, price), oasQuote.getDiscountCurveSymbol(),
                            scenario);
                }
            }
        };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double zSpreadFromPrice(final PriceQuote quote, final Scenario scenario) {
        return zSpreadFromPrice(quote, quote.getMarket().getDiscountCurveSymbol(), scenario);
    }

    /**
     * The z-spread from a price, on the curve the scenario holds under {@code curveSymbol}. A quote that names its
     * curve (a {@link ZSpreadQuote} or an {@link OASQuote} turned into a price) passes that curve, so the z-spread is
     * solved on the curve it was priced on; a {@link PriceQuote}, which names none, passes its market's discount curve.
     */
    private double zSpreadFromPrice(final PriceQuote quote, final Symbol<ZeroRateCurve> curveSymbol,
            final Scenario scenario) {
        final ZeroRateCurve zeroCurve = scenario.requireFactor(curveSymbol);
        return CashflowZSpreadCalculations.zSpreadFromPrice(getCashflows(), quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), zeroCurve, getOptions(), getOptionConvention(), scenario,
                getPriceConvention(), BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ZSpreadAnalysis zSpreadAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        return zSpreadAnalysisFromPrice(quote, quote.getMarket().getDiscountCurveSymbol(), scenario);
    }

    /**
     * The z-spread analysis from a price, on the curve the scenario holds under {@code curveSymbol}, chosen as for
     * {@link #zSpreadFromPrice(PriceQuote, Symbol, Scenario)}.
     */
    private ZSpreadAnalysis zSpreadAnalysisFromPrice(final PriceQuote quote, final Symbol<ZeroRateCurve> curveSymbol,
            final Scenario scenario) {
        final ZeroRateCurve zeroCurve = scenario.requireFactor(curveSymbol);
        return CashflowZSpreadCalculations.zSpreadAnalysisFromPrice(getCashflows(), quote.getTradeDate(),
                quote.getSettleDate(), quote.getValue(), zeroCurve, getOptions(), getOptionConvention(),
                scenario, getPriceConvention(), BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: OAS
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double oasFromQuote(final Quote quote, final Scenario scenario) {
        Preconditions.notNull(quote, scenario);
        return switch (quote) {
            case PriceQuote priceQuote ->
                oasFromPrice(priceQuote, scenario);
            case YieldQuote yieldQuote -> {
                double price = priceFromYield(yieldQuote, scenario);
                yield oasFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case SpreadQuote spreadQuote -> {
                double price = priceFromYield(spreadQuote.asYieldQuote(scenario), scenario);
                yield oasFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case ZSpreadQuote zSpreadQuote -> {
                if (hasRateDependentOptions()) {
                    double price = priceFromZSpread(zSpreadQuote, scenario);
                    yield oasFromPrice(Quote.ofPriceLike(quote, price), zSpreadQuote.getDiscountCurveSymbol(),
                            quote.getMarket().getVolatilitySymbol(), scenario);
                } else {
                    yield quote.getValue();
                }
            }
            case OASQuote oasQuote ->
                quote.getValue();
        };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OASAnalysis oasAnalysisFromQuote(final Quote quote, final Scenario scenario) {
        Preconditions.notNull(quote, scenario);
        return switch (quote) {
            case PriceQuote priceQuote ->
                oasAnalysisFromPrice(priceQuote, scenario);
            case YieldQuote yieldQuote -> {
                double price = priceFromYield(yieldQuote, scenario);
                yield oasAnalysisFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case SpreadQuote spreadQuote -> {
                double price = priceFromYield(spreadQuote.asYieldQuote(scenario), scenario);
                yield oasAnalysisFromPrice(Quote.ofPriceLike(quote, price), scenario);
            }
            case ZSpreadQuote zSpreadQuote -> {
                if (hasRateDependentOptions()) {
                    double price = priceFromZSpread(zSpreadQuote, scenario);
                    yield oasAnalysisFromPrice(Quote.ofPriceLike(quote, price), zSpreadQuote.getDiscountCurveSymbol(),
                            quote.getMarket().getVolatilitySymbol(), scenario);
                } else {
                    yield optionFreeOASAnalysis(priceAnalysisFromZSpread(zSpreadQuote, scenario),
                            quote.getMarket().getVolatilitySymbol(), scenario);
                }
            }
            case OASQuote oasQuote -> {
                if (hasRateDependentOptions()) {
                    double price = priceFromOAS(oasQuote, scenario);
                    // TODO: This should re-use the lattice if it was built for the price calculation
                    yield oasAnalysisFromPrice(Quote.ofPriceLike(quote, price), oasQuote.getDiscountCurveSymbol(),
                            oasQuote.getVolatilitySymbol(), scenario);
                } else {
                    yield optionFreeOASAnalysis(priceAnalysisFromZSpread(oasQuote.asZSpreadQuote(), scenario),
                            oasQuote.getVolatilitySymbol(), scenario);
                }
            }
        };
    }

    /**
     * The OAS analysis of a bond with no options whose exercise depends on rates, on the curve (F-007 requirements
     * R-23): its z-spread analysis at the quoted spread, with the volatility the scenario holds under
     * {@code volatilitySymbol}, or none, since such a bond needs none. The maximum life is the years on the curve's
     * day count from settlement to the date the z-spread analysis redeems the bond, as R-18 measures it on the
     * lattice, and 0 when no principal is left to pay: settled after that date, it would count back.
     */
    private static OASAnalysis optionFreeOASAnalysis(final ZSpreadAnalysis analysis,
            final Symbol<FactorPath<Double>> volatilitySymbol, final Scenario scenario) {
        final FactorPath<Double> volatilityPath = scenario.getFactor(volatilitySymbol);
        final double maxLife = Math.max(0.0, analysis.getZeroCurve().getDayCount()
                .yearFraction(analysis.getSettleDate(), analysis.getPriceToDate()));
        return new OASAnalysis(analysis, volatilityPath, maxLife);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double oasFromPrice(final PriceQuote quote, final Scenario scenario) {
        return oasFromPrice(quote, quote.getMarket().getDiscountCurveSymbol(), quote.getMarket().getVolatilitySymbol(),
                scenario);
    }

    /**
     * The OAS from a price, on the lattice for {@code curveSymbol} and {@code volatilitySymbol}. A quote that names
     * its curve or volatility (a {@link ZSpreadQuote} or an {@link OASQuote} turned into a price) passes those, so the
     * OAS is solved on the curve it was priced on; a {@link PriceQuote}, which names neither, passes its market's.
     */
    private double oasFromPrice(final PriceQuote quote, final Symbol<ZeroRateCurve> curveSymbol,
            final Symbol<FactorPath<Double>> volatilitySymbol, final Scenario scenario) {
        final RateLattice lattice = getLatticeFromScenario(quote, curveSymbol, volatilitySymbol, scenario);
        return CashflowOASCalculations.oasFromPrice(getCashflows(), quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), lattice, getOptions(), getOptionConvention(), scenario, getPriceConvention(),
                BondCalculations.DEFAULT_OAS_SOLVER_CONFIG);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OASAnalysis oasAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        return oasAnalysisFromPrice(quote, quote.getMarket().getDiscountCurveSymbol(),
                quote.getMarket().getVolatilitySymbol(), scenario);
    }

    /**
     * The OAS analysis from a price, on the lattice for {@code curveSymbol} and {@code volatilitySymbol}, chosen as
     * for {@link #oasFromPrice(PriceQuote, Symbol, Symbol, Scenario)}.
     */
    private OASAnalysis oasAnalysisFromPrice(final PriceQuote quote, final Symbol<ZeroRateCurve> curveSymbol,
            final Symbol<FactorPath<Double>> volatilitySymbol, final Scenario scenario) {
        final RateLattice lattice = getLatticeFromScenario(quote, curveSymbol, volatilitySymbol, scenario);
        return CashflowOASCalculations.oasAnalysisFromPrice(getCashflows(), quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), lattice, getOptions(), getOptionConvention(), scenario, getPriceConvention(),
                BondCalculations.DEFAULT_OAS_SOLVER_CONFIG);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Other
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate settleDate(final LocalDate tradeDate) {
        return settleDate(tradeDate, firstSettleDate, getCalendar(), getMarket().getDefaultSettleDelay());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double notional(final LocalDate settleDate, final Scenario scenario) {
        return CashflowCalculations.remainingNotional(getCashflows(), settleDate, scenario);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double maturityInYears(final LocalDate settleDate) {
        return yieldBasis.getDayCount().yearFraction(settleDate, maturityDate);
      }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasOptions() {
        return !getOptions().isEmpty();
    }

    /**
     * The date a payment scheduled on a date is paid on: the date adjusted by the date adjustment on the bond's
     * payment calendar, which is its calendar, or its market's payment calendar
     * ({@link BondMarket#getDefaultPaymentCalendar()}) when its calendar is the market's default calendar, as a
     * fixed-coupon bond's payments are (31 CFR 356.30(a); F-006 design section 11.1).
     *
     * @param market         The bond's market.
     * @param calendar       The bond's calendar.
     * @param dateAdjustment The bond's date adjustment.
     * @param scheduledDate  The date the payment is scheduled for.
     * @return the payment date.
     * @throws NullPointerException if an argument is {@code null}.
     */
    protected static LocalDate paymentDate(final BondMarket market, final Calendar calendar,
            final DateAdjustment dateAdjustment, final LocalDate scheduledDate) {
        Objects.requireNonNull(market, "market");
        Objects.requireNonNull(calendar, "calendar");
        Objects.requireNonNull(dateAdjustment, "dateAdjustment");
        Objects.requireNonNull(scheduledDate, "scheduledDate");
        final Calendar paymentCalendar = calendar.equals(market.getDefaultCalendar())
                ? market.getDefaultPaymentCalendar() : calendar;
        return dateAdjustment.adjust(scheduledDate, paymentCalendar);
    }

    /**
     * The terms the pricing engine prices the bond by (F-001 requirements R-03, design section 14.1): its cash flows,
     * options, option convention, yield basis, price convention, market convention, discount-to function and accrued
     * interest ({@link #accruedInterest(LocalDate, Scenario)}, so a subclass's own convention is kept), with its times
     * measured in coupon periods.
     *
     * @return the terms.
     */
    @Override
    public PricingTerms getPricingTerms() {
        return pricingTermsBuilder().build();
    }

    /**
     * A builder of the bond's terms, with what {@link #getPricingTerms()} sets, for a subclass to complete: a zero's
     * time measure, say.
     *
     * @return a builder of the bond's terms.
     */
    protected final PricingTerms.Builder pricingTermsBuilder() {
        return PricingTerms.builder(getCashflows(), getMarket().getMarketConvention(), getPriceConvention())
                .setOptions(getOptions())
                .setDefaultOptionConvention(getOptionConvention())
                .setYieldBasis(getYieldBasis())
                .setDiscountTo(discountTo())
                .setAccruedInterest(this::accruedInterest);
    }

    /**
     * The date each cash flow is discounted to, as the market convention says (F-006 requirements D-7): its
     * scheduled date or its payment date.
     *
     * @return the function giving the date discounted to.
     */
    protected final Function<Cashflow, LocalDate> discountTo() {
        return getMarket().getMarketConvention().getDiscountTo() == MarketConvention.DiscountTo.SCHEDULED_DATE
            ? Cashflow::getScheduledDate : Cashflow::getDate;
    }

    /**
     * The market convention's yield solver configuration (F-006 design section 3.7), used where the caller gives
     * none: the convention's own, or {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG} where it sets none.
     *
     * @return the solver configuration.
     */
    protected final SolverConfig yieldSolverConfig() {
        return marketYieldSolverConfig().orElse(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
    }

    /**
     * The yield solver configuration the market convention sets, if any (F-006 design section 3.7): with one, a
     * closed-form yield is bounded as a solved one is; with none, it is not, as before F-006.
     *
     * @return the market convention's solver configuration, or empty.
     */
    protected final Optional<SolverConfig> marketYieldSolverConfig() {
        return getMarket().getMarketConvention().getYieldSolverConfig();
    }

    /**
     * The basis a yield quote's yield is in: the basis it names, or else the bond's yield basis (F-006 design section
     * 3.6).
     *
     * @param quote the yield quote.
     * @return the basis of its yield.
     */
    protected final InterestRateBasis yieldBasisOf(final YieldQuote quote) {
        return quote.getBasis().orElse(yieldBasis);
    }

    /**
     * An option with its market's days of notice after trade (F-006 requirements D-6), given to it when the bond is
     * built: an option whose style has none given takes the market's, still not given, so it takes another market's
     * when reused there; one whose style the caller gave some, zero included, keeps them, as the caller's setting
     * (requirements R-21, design 10.5).
     *
     * @param option the option.
     * @param noticeAfterTradeDays the market convention's days of notice after trade.
     * @return the option with the days of notice after trade.
     */
    protected static EmbeddedOption withMarketNoticeAfterTrade(final EmbeddedOption option,
            final int noticeAfterTradeDays) {
        return option.getExerciseStyle().isNoticeAfterTradeDaysGiven()
            ? option : option.withMarketNoticeAfterTradeDays(noticeAfterTradeDays);
    }

    private static LocalDate settleDate(final LocalDate tradeDate, final LocalDate firstSettleDate,
            final Calendar holidayCalendar, final int settleDateOffset) {

        LocalDate settleDate = holidayCalendar.plusBusinessDays(tradeDate, settleDateOffset);
        if (tradeDate.isBefore(firstSettleDate)) {
            settleDate = firstSettleDate;
        }
        return settleDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getFirstSettleDate() {
        return firstSettleDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public InterestRateBasis getYieldBasis() {
        return yieldBasis;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PriceConvention getPriceConvention() {
        return priceConvention;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getOriginalNotional() {
        return originalNotional;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getOfferingPrice() {
        return offeringPrice;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getOfferingYield() {
        return offeringYield;
    }

    /**
     * The lattice for an OAS quote, on the curve and volatility it names (#57).
     */
    private RateLattice getLatticeFromScenario(final OASQuote quote, final Scenario scenario) {
        return getLatticeFromScenario(quote, quote.getDiscountCurveSymbol(), quote.getVolatilitySymbol(), scenario);
    }

    /**
     * The lattice for a quote on a curve and volatility: the one the scenario holds under the curve's lattice symbol,
     * which the OAS calculation checks starts on the quote's settlement date (F-007 R-11), or else one built on the
     * scenario's curve and volatility under those symbols, rooted at the quote's settlement date (F-007 R-10,
     * {@code CashflowOASCalculations.lattice}). The lattice symbol of the quote's market's discount curve is the
     * market's {@link com.soliscode.quant.market.Market#getDiscountLatticeSymbol() discount-lattice symbol}, and of
     * any other curve its key, as that method keys it by default. A held lattice is keyed by its curve only, so it is
     * used whatever the volatility symbol (the user's decision, #57).
     */
    private RateLattice getLatticeFromScenario(final Quote quote, final Symbol<ZeroRateCurve> curveSymbol,
            final Symbol<FactorPath<Double>> volatilitySymbol, final Scenario scenario) {
        final Symbol<RateLattice> latticeSymbol = curveSymbol.equals(quote.getMarket().getDiscountCurveSymbol())
                ? quote.getMarket().getDiscountLatticeSymbol()
                : Symbol.of(curveSymbol.getKey(), RateLattice.class);
        if (scenario.hasFactor(latticeSymbol)) {
            return scenario.requireFactor(latticeSymbol);
        } else {
            ZeroRateCurve zeroCurve = scenario.requireFactor(curveSymbol);
            FactorPath<Double> volatilityPath = scenario.requireFactor(volatilitySymbol);
            return CashflowOASCalculations.lattice(getCashflows(), quote.getTradeDate(), quote.getSettleDate(),
                    getOptions(), getOptionConvention(), scenario, zeroCurve, volatilityPath);
        }
    }

    /**
     * This is the base class for Builder classes for subclasses of {@code AbstractBond}. It handles
     * copy semantics and setter methods for the fields of {@code Bond}.
     *
     * @param <B> The most derived builder class that instances will be created of.
     * @param <I> The instrument class that is created by this builder.
     * @see com.soliscode.common.core.builder.Builder
     */
    public abstract static class Builder<B extends Bond.Builder<B, I>, I extends Bond>
            extends AbstractInstrument.Builder<B, BondMarket, I> implements Bond.Builder<B, I> {

        /** The original notional value to use for the bond when it is not set in the builder. */
        protected static final double DEFAULT_ORIGINAL_NOTIONAL = 100.0;

        private Optional<LocalDate> firstSettleDateOption;
        private Optional<LocalDate> maturityDateOption;
        private Optional<Double> originalNotionalOption;
        private Optional<Double> offeringYieldOption;
        private Optional<Double> offeringPriceOption;
        private Optional<DayCount> yieldDayCountOption;
        private Optional<Frequency> yieldFrequencyOption;
        private Optional<Compounding> yieldCompoundingOption;
        private Optional<PriceConvention> priceConventionOption;
        private Optional<InterestRateBasis> yieldFinalPeriodBasisOption = Optional.empty();
        private boolean yieldBasisGiven;

        /**
         * Create a builder with no field values set. Some mandatory fields must be set in order
         * to successfully build a bond, depending on the type of bond builder.
         */
        protected Builder() {
            super();
            this.firstSettleDateOption = Optional.empty();
            this.maturityDateOption = Optional.empty();
            this.originalNotionalOption = Optional.empty();
            this.offeringYieldOption = Optional.empty();
            this.offeringPriceOption = Optional.empty();
            this.yieldDayCountOption = Optional.empty();
            this.yieldFrequencyOption = Optional.empty();
            this.yieldCompoundingOption = Optional.empty();
            this.priceConventionOption = Optional.empty();
        }

        /**
         * Construct a builder from another builder. All the fields that were set on the first
         * builder will be set in the new builder.
         * @param other A builder to copy the state of.
         */
        protected Builder(final Builder<B, I> other) {
            super(other);
            this.firstSettleDateOption = other.firstSettleDateOption;
            this.maturityDateOption = other.maturityDateOption;
            this.originalNotionalOption = other.originalNotionalOption;
            this.offeringYieldOption = other.offeringYieldOption;
            this.offeringPriceOption = other.offeringPriceOption;
            this.yieldDayCountOption = other.yieldDayCountOption;
            this.yieldFrequencyOption = other.yieldFrequencyOption;
            this.yieldCompoundingOption = other.yieldCompoundingOption;
            this.priceConventionOption = other.priceConventionOption;
            this.yieldFinalPeriodBasisOption = other.yieldFinalPeriodBasisOption;
            this.yieldBasisGiven = other.yieldBasisGiven;
        }

        /**
         * Create a builder initialized with the field values of the bond passed as an argument. Since
         * bond objects are immutable, there is no point in using a copy constructor. This should be used
         * where a copy of a bond is needed with some modifications.
         *
         * @param other The bond to copy the field values from.
         * @throws NullPointerException if the {@code other} argument is null.
         */
        protected Builder(final Bond other) {
            super(other);
            this.firstSettleDateOption = Optional.of(other.getFirstSettleDate());
            this.maturityDateOption = Optional.of(other.getMaturityDate());
            this.originalNotionalOption = Optional.of(other.getOriginalNotional());
            this.offeringYieldOption = Optional.of(other.getOfferingYield());
            this.offeringPriceOption = Optional.of(other.getOfferingPrice());
            this.yieldDayCountOption = Optional.of(other.getYieldBasis().getDayCount());
            this.yieldFrequencyOption = Optional.of(other.getYieldBasis().getFrequency());
            this.yieldCompoundingOption = Optional.of(other.getYieldBasis().getCompounding());
            this.priceConventionOption = Optional.of(other.getPriceConvention());
            this.yieldFinalPeriodBasisOption = other.getYieldBasis().getFinalPeriodBasis();
            this.yieldBasisGiven = true;
        }

        /**
         * Creates a builder and sets the default values from a specification.
         *
         * @param spec The specification that sets the default values.
         */
        protected Builder(final BondSpec<B, I> spec) {
            this();
            spec.setDefaults(self());
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setMarket(final BondMarket market) {
            super.setMarket(market);
            setYieldBasisFromMarket(market.getDefaultYieldBasis());
            setPriceConvention(market.getDefaultPriceConvention());
            return self();
        }

        /**
         * Sets the yield basis to a market's default, so that the bond takes its yield basis from its market's
         * convention when it is built ({@link #isYieldBasisGiven()} is then {@code false}; F-006 design section 4).
         *
         * @param yieldBasis the market's default yield basis
         */
        protected final void setYieldBasisFromMarket(final InterestRateBasis yieldBasis) {
            this.yieldDayCountOption = Optional.of(yieldBasis.getDayCount());
            this.yieldFrequencyOption = Optional.of(yieldBasis.getFrequency());
            this.yieldCompoundingOption = Optional.of(yieldBasis.getCompounding());
            this.yieldFinalPeriodBasisOption = yieldBasis.getFinalPeriodBasis();
            this.yieldBasisGiven = false;
        }

        /**
         * Whether the caller set the yield basis, or any part of it, since the market's defaults were set. A bond
         * whose yield basis the caller gave uses it as given, with the final-period basis it holds, if any; any
         * other takes its yield basis from its market's convention when it is built (F-006 design section 4).
         *
         * @return {@code true} if the caller set the yield basis
         */
        public boolean isYieldBasisGiven() {
            return yieldBasisGiven;
        }

        /**
         * The final-period basis of the yield basis the caller set ({@link InterestRateBasis#getFinalPeriodBasis()}).
         *
         * @return the final-period basis, or empty for none
         */
        public Optional<InterestRateBasis> getYieldFinalPeriodBasis() {
            return yieldFinalPeriodBasisOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setFirstSettleDate(final LocalDate firstSettlementDate) {
            this.firstSettleDateOption = Optional.of(firstSettlementDate);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<LocalDate> getFirstSettleDate() {
            return firstSettleDateOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setMaturityDate(final LocalDate maturityDate) {
            this.maturityDateOption = Optional.of(maturityDate);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<LocalDate> getMaturityDate() {
            return maturityDateOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setYieldBasis(final InterestRateBasis yieldBasis) {
            this.yieldDayCountOption = Optional.of(yieldBasis.getDayCount());
            this.yieldFrequencyOption = Optional.of(yieldBasis.getFrequency());
            this.yieldCompoundingOption = Optional.of(yieldBasis.getCompounding());
            this.yieldFinalPeriodBasisOption = yieldBasis.getFinalPeriodBasis();
            this.yieldBasisGiven = true;
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setYieldDayCount(final DayCount dayCount) {
            this.yieldDayCountOption = Optional.of(dayCount);
            this.yieldBasisGiven = true;
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<DayCount> getYieldDayCount() {
            return yieldDayCountOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setYieldFrequency(final Frequency frequency) {
            this.yieldFrequencyOption = Optional.of(frequency);
            this.yieldBasisGiven = true;
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Frequency> getYieldFrequency() {
            return yieldFrequencyOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setYieldCompounding(final Compounding compounding) {
            this.yieldCompoundingOption = Optional.of(compounding);
            this.yieldBasisGiven = true;
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Compounding> getYieldCompounding() {
            return yieldCompoundingOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setOriginalNotional(final double notional) {
            this.originalNotionalOption = Optional.of(notional);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Double> getOriginalNotional() {
            return originalNotionalOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setOfferingYield(final double offeringYield) {
            this.offeringYieldOption = Optional.of(offeringYield);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Double> getOfferingYield() {
            return offeringYieldOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setOfferingPrice(final double offeringPrice) {
            this.offeringPriceOption = Optional.of(offeringPrice);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Double> getOfferingPrice() {
            return offeringPriceOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setPriceConvention(final PriceConvention priceConvention) {
            this.priceConventionOption = Optional.of(priceConvention);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<PriceConvention> getPriceConvention() {
            return priceConventionOption;
        }
    }
}
