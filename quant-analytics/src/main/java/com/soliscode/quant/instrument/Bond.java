/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.soliscode.quant.calc.BondAnalysis;
import com.soliscode.quant.calc.OASAnalysis;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.calc.ZSpreadAnalysis;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.option.OptionHostBuilder;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

/**
 * This is the common interface for all bond instruments. A bond is a debt security that represents a loan made by an
 * investor to a borrower, typically a corporation or government entity. When an investor purchases a bond, they are
 * essentially lending money to the bond issuer in exchange for regular interest payments and the return of the
 * principal investment at the end of the bond's term, known as its maturity date.
 *
 * The bond calculations provided by this interface are intended to be used when performing analyses on a portfolio of
 * bonds of mixed types. If the specific type of bond is known, versions of these functions that do not require a
 * `Scenario` object can be used instead. The versions of these functions that are specific to the type of bond
 * can be found in the following interfaces:
 *
 * <dl>
 * <dt>{@link FixedRateBond}</dt>
 * <dd>Does not require any additional inputs.</dd>
 * <dt>{@link FloatingRateBond}</dt>
 * <dd>Requires a {@link RatePath} to calculate interest payments.</dd>
 * </dl>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Bond  extends Instrument<BondMarket> {

    /**
     * Creates a new instance of this bond with a different convention for handling options during calculations.
     * @param convention The new option convention.
     * @return a new instance of the bond.
     * @see OptionConvention
     */
    Bond withOptionConvention(OptionConvention convention);

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Computes the present value from the price. The present value will be the price minus any accrued interest. For
     * discount bonds, the present value will be equal to the price, since they have no coupon payments that would
     * result in  accrued interest.
     *
     * @param quote the price quote for the bond.
     * @param scenario The market scenario to use for bonds with uncertain cashflows.
     * @return The present value of the bond.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double presentValueFromPrice(PriceQuote quote, Scenario scenario);

    /**
     * Calculate the present value from the yield for a settlement date. The yield is the rate of return used to
     * calculate the present value of all the cashflows.
     *
     * ## Scenario Requirements
     * The `scenario` argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For indexed or floating rate bonds, it must contain the {@link FactorPath} or {@link RatePath} to
     * use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote the yield quote for the bond.
     * @param scenario the market scenario to use for bonds with uncertain cashflows.
     * @return The present of the bond.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double presentValueFromYield(YieldQuote quote, Scenario scenario);

    /**
     * Calculate the present value from the spread to the zero-rate curve (z-spread) for the bond. Each cashflow will
     * be discounted to the settlement date using the z-spread applied to the zero rate curve. Any embedded options
     * will be considered based upon the option convention for the bond.
     *
     * ## Scenario Requirements
     * The `scenario` argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain the {@link ZeroRateCurve} used to discount the cashflows. For
     * indexed or floating rate bonds, it must contain the {@link FactorPath} or {@link RatePath} to use to calculate
     * the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote The z-spread quote for the bond.
     * @param scenario The market scenario to use for bonds with uncertain cashflows.
     * @return the present value.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double presentValueFromZSpread(ZSpreadQuote quote, Scenario scenario);

    /**
     * Calculate the present value from the option-adjusted spread to a binomial lattice built from the zero rate curve
     * for the bond. Any embedded options will be considered based upon the option convention for the bond.
     *
     * ## Scenario Requirements
     * The `scenario` argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain either the {@link RateLattice} to discount the cashflows on,
     * starting on the quote's settlement date, or else the {@link ZeroRateCurve} and {@link FactorPath} of
     * volatilities from which the bond builds one, rooted at that date. The curve and volatility are those the quote
     * names ({@link OASQuote#getDiscountCurveSymbol()}, {@link OASQuote#getVolatilitySymbol()}). The lattice is held
     * under the quote's market's {@link BondMarket#getDiscountLatticeSymbol() discount-lattice symbol} when the quote
     * names that market's discount curve, and under the key of any other curve it names; a held lattice is used
     * whatever volatility the quote names. The present value, price and analysis from an {@link OASQuote}, and the
     * OAS and its analysis from a {@link PriceQuote} on the same symbols, all value on that one lattice. For indexed
     * or floating rate bonds, it must contain the
     * {@link FactorPath} or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     *
     * @param quote The OAS quote for the bond.
     * @param scenario The market scenario to use for bonds with uncertain cashflows.
     * @return the present value.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double presentValueFromOAS(OASQuote quote, Scenario scenario);

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the price of the bond from a market quote and a market scenario.
     *
     * @param quote     The quote for the instrument in the market.
     * @param scenario  The market scenario to use.
     * @return the price.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double priceFromQuote(Quote quote, Scenario scenario);

    /**
     * Calculates the price of the bond from a market quote and a market scenario.
     *
     * @param quote     The quote for the instrument in the market.
     * @param scenario  The market scenario to use.
     * @return the price.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    BondAnalysis priceAnalysisFromQuote(Quote quote, Scenario scenario);

    /**
     * Calculate the price from the yield for a trade date. The yield is the rate of return used to calculate the
     * present value of all the cashflows. The price will be calculated from the present value based upon the accrued
     * interest (for coupon paying bonds) and the {@link PriceConvention} that will
     * determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price).
     *
     * ## Scenario Requirements
     * For indexed or floating rate bonds, a {@link Scenario} must be provided that contains the {@link FactorPath}
     * or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * ## The basis of the yield
     * A quote that names the basis of its yield ({@link YieldQuote#getBasis()}) is priced in that basis; any other in
     * the bond's yield basis (F-006 design section 3.6).
     *
     * @param quote     The yield quote for the instrument in the market.
     * @param scenario  The market scenario to use.
     * @return The price of the bond at the time of the trade.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double priceFromYield(YieldQuote quote, Scenario scenario);

    /**
     * Analyze the price and the yield for a trade date. The yield is the rate of return used to calculate the present
     * value of all the cashflows. The price will be calculated from the present value based upon the accrued
     * interest (for coupon paying bonds) and the {@link PriceConvention} that will
     * determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price).
     *
     * The analysis object that is returned will contain other related measures for the bond at that yield. For a
     * complete description of the measures see {@link YieldAnalysis}.
     *
     * ## Scenario Requirements
     * For indexed or floating rate bonds, a {@link Scenario} must be provided that contains the {@link FactorPath}
     * or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote     The yield quote for the instrument in the market.
     * @param scenario  The market scenario to use.
     * @return An analysis object that contains related measures in addition to the price and yield.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    YieldAnalysis priceAnalysisFromYield(YieldQuote quote, Scenario scenario);

    /**
     * Calculate the price from the z-spread for the bond. Each cashflow will be discounted to the settlement
     * date using the z-spread applied to the rate curve.
     *
     * ## Scenario Requirements
     * The {@code scenario} argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain the {@link ZeroRateCurve} used to discount the cashflows. For
     * indexed or floating rate bonds, a {@link Scenario} must be provided that contains
     * the {@link FactorPath} or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote The z-spread quote for the instrument in the market.
     * @param scenario The market scenario to use.
     * @return the price for the bond based upon the z-spread.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double priceFromZSpread(ZSpreadQuote quote, Scenario scenario);

    /**
     * Analyze the price and the z-spread for the bond. Each cashflow will be discounted to the settlement
     * date using the z-spread applied to the rate curve.
     *
     * The analysis object that is returned will contain other related measures for the bond at that z-spread. For a
     * complete description of the measures see {@link ZSpreadAnalysis}.
     *
     * ## Scenario Requirements
     * The {@code scenario} argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain the {@link ZeroRateCurve} used to discount the cashflows. For
     * indexed or floating rate bonds, a {@link Scenario} must be provided that contains
     * the {@link FactorPath} or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote The z-spread quote for the instrument in the market.
     * @param scenario    The market scenario to use.
     * @return the price for the bond based upon the z-spread.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    ZSpreadAnalysis priceAnalysisFromZSpread(ZSpreadQuote quote, Scenario scenario);

    /**
     * Calculate the price from the oas for the bond. Each cashflow will be discounted to the settlement
     * date using the oas applied to the discount curve and volatility. The valuation will be done using a binomial
     * rate lattice to account for option exercise.
     *
     * The analysis object that is returned will contain other related measures for the bond at that oas. For a
     * complete description of the measures see {@link OASAnalysis}.
     *
     * ## Scenario Requirements
     * The {@code scenario} argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain either the {@link RateLattice} to discount the cashflows on,
     * starting on the quote's settlement date, or else the {@link ZeroRateCurve} and {@link FactorPath} of
     * volatilities from which the bond builds one, rooted at that date. The curve and volatility are those the quote
     * names ({@link OASQuote#getDiscountCurveSymbol()}, {@link OASQuote#getVolatilitySymbol()}). The lattice is held
     * under the quote's market's {@link BondMarket#getDiscountLatticeSymbol() discount-lattice symbol} when the quote
     * names that market's discount curve, and under the key of any other curve it names; a held lattice is used
     * whatever volatility the quote names. The present value, price and analysis from an {@link OASQuote}, and the
     * OAS and its analysis from a {@link PriceQuote} on the same symbols, all value on that one lattice. For indexed
     * or floating rate bonds, it must contain the
     * {@link FactorPath} or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote The oas quote for the instrument in the market.
     * @param scenario    The market scenario to use.
     * @return the price for the bond based upon the z-spread.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double priceFromOAS(OASQuote quote, Scenario scenario);

    /**
     * Calculate the price from the oas for the bond. Each cashflow will be discounted to the settlement
     * date using the oas applied to the discount curve and volatility. The valuation will be done using a binomial
     * rate lattice to account for option exercise.
     *
     * ## Scenario Requirements
     * The `scenario` argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain either the {@link RateLattice} to discount the cashflows on,
     * starting on the quote's settlement date, or else the {@link ZeroRateCurve} and {@link FactorPath} of
     * volatilities from which the bond builds one, rooted at that date. The curve and volatility are those the quote
     * names ({@link OASQuote#getDiscountCurveSymbol()}, {@link OASQuote#getVolatilitySymbol()}). The lattice is held
     * under the quote's market's {@link BondMarket#getDiscountLatticeSymbol() discount-lattice symbol} when the quote
     * names that market's discount curve, and under the key of any other curve it names; a held lattice is used
     * whatever volatility the quote names. The present value, price and analysis from an {@link OASQuote}, and the
     * OAS and its analysis from a {@link PriceQuote} on the same symbols, all value on that one lattice. For indexed
     * or floating rate bonds, it must contain the
     * {@link FactorPath} or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote The oas quote for the instrument in the market.
     * @param scenario    The market scenario to use.
     * @return the price for the bond based upon the z-spread.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    OASAnalysis priceAnalysisFromOAS(OASQuote quote, Scenario scenario);

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the price of the bond from a market quote and a market scenario.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote      The quote for the instrument in the market.
     * @param scenario   The market scenario to use.
     * @return the yield.
     * @throws IllegalArgumentException if the result is solved from a price and no cash flow remains after the
     *         quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double yieldFromQuote(Quote quote, Scenario scenario);

    /**
     * Analyze the yield of the bond from a market quote and a market scenario.
     *
     * The analysis object that is returned will contain other related measures for the bond at that quote. For a
     * complete description of the measures see {@link YieldAnalysis}.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote      The quote for the instrument in the market.
     * @param scenario   The market scenario to use.
     * @return the yield.
     * @throws IllegalArgumentException if the result is solved from a price and no cash flow remains after the
     *         quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    YieldAnalysis yieldAnalysisFromQuote(Quote quote, Scenario scenario);

    /**
     * Calculate the yield from the price for a trade date. The yield is the rate of return used to calculate the
     * present value of all the cashflows. The yield will be calculated from the present value based upon the price
     * and accrued interest (for coupon paying bonds) and the {@link PriceConvention} that
     * will determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price).
     *
     * ## Scenario Requirements
     * For indexed or floating rate bonds, a {@link Scenario} must be provided that contains the {@link FactorPath}
     * or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote      The quote for the instrument in the market.
     * @param scenario  The market scenario to use.
     * @return The yield of the bond at the time of the trade.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double yieldFromPrice(PriceQuote quote, Scenario scenario);

    /**
     * Calculate the yield from the price for a trade date. The yield is the rate of return used to calculate the
     * present value of all the cashflows. The yield will be calculated from the present value based upon the price
     * and accrued interest (for coupon paying bonds) and the {@link PriceConvention} that
     * will determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price).
     *
     * The analysis object that is returned will contain other related measures for the bond at that price. For a
     * complete description of the measures see {@link YieldAnalysis}.
     *
     * ## Scenario Requirements
     * For indexed or floating rate bonds, a {@link Scenario} must be provided that contains the {@link FactorPath}
     * or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote      The quote for the instrument in the market.
     * @param scenario   The market scenario to use.
     * @return The yield of the bond at the time of the trade.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    YieldAnalysis yieldAnalysisFromPrice(PriceQuote quote, Scenario scenario);

    /**
     * Calculate the yield from the price for a trade date, as {@link #yieldFromPrice(PriceQuote, Scenario)} does,
     * solved within the accuracy, evaluations and bounds of the caller's solver configuration in place of the
     * market's ({@link com.soliscode.quant.market.MarketConvention#getYieldSolverConfig()}; F-006 design section
     * 3.7). A price that no yield within the bounds gives is refused with the solver's
     * {@code SolverException} ({@code NO_BRACKET}).
     *
     * @param quote        The quote for the instrument in the market.
     * @param scenario     The market scenario to use.
     * @param solverConfig The accuracy, evaluations and bounds of the yield solver.
     * @return The yield of the bond at the time of the trade.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double yieldFromPrice(PriceQuote quote, Scenario scenario, SolverConfig solverConfig);

    /**
     * Calculate the yield and its related measures from the price for a trade date, as
     * {@link #yieldAnalysisFromPrice(PriceQuote, Scenario)} does, solved within the accuracy, evaluations and bounds
     * of the caller's solver configuration in place of the market's (F-006 design section 3.7).
     *
     * @param quote        The quote for the instrument in the market.
     * @param scenario     The market scenario to use.
     * @param solverConfig The accuracy, evaluations and bounds of the yield solver.
     * @return The yield of the bond at the time of the trade.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    YieldAnalysis yieldAnalysisFromPrice(PriceQuote quote, Scenario scenario, SolverConfig solverConfig);

    /**
     * Calculate the yield from the price for a trade date stated in a basis other than the bond's own, such as a
     * Treasury bill's discount rate (simple discount on Actual/360, 31 CFR Part 356, Appendix B, Section VI.C) or its
     * money-market yield (simple interest on Actual/360, Section I.C) (F-006 design section 3.6). The yield is the
     * rate in that basis, with its final-period basis if it holds one, that gives the price, with the bond's cash
     * flows, options and market convention otherwise as {@link #yieldFromPrice(PriceQuote, Scenario)} uses them.
     *
     * @param quote    The quote for the instrument in the market.
     * @param basis    The basis the yield is stated in.
     * @param scenario The market scenario to use.
     * @return The yield of the bond, in the basis, at the time of the trade.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws NullPointerException if {@code basis} is {@code null}.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double yieldFromPrice(PriceQuote quote, InterestRateBasis basis, Scenario scenario);

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield to Worst
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the price from the yield to worst for a trade date: the lowest of the prices to each date on which the
     * issuer may call the bond in whole and to maturity, at the quote's yield. This is MSRB Rule G-15's lower of call
     * or maturity (G-15(a)(i)(A)(5)) and FINRA's "the lower of yield to call (if the bond is callable) or yield to
     * maturity, or so-called "yield-to-worst"" (Regulatory Notice 08-52), as
     * {@link com.soliscode.quant.calc.CashflowYieldToWorstCalculations} computes it (F-006 design section 12).
     *
     * ## Embedded Options
     * The redemptions tried are each exercise date after settlement of an in-whole call
     * ({@link com.soliscode.quant.option.EmbeddedFullCallOption}) and maturity; a certain redemption (a pre-refunding
     * or a mandatory tender) is on every path. The bond's {@link OptionConvention} is not read: yield to worst fixes
     * which redemptions are tried. A bond without options is priced to maturity, as
     * {@link #priceFromYield(YieldQuote, Scenario)} prices it.
     *
     * ## The conventions
     * Each redemption is priced as {@link #priceFromYield(YieldQuote, Scenario)} prices: with the bond's cash flows,
     * price convention and market convention, and the yield basis the quote names
     * ({@link YieldQuote#getBasis()}), else the bond's.
     *
     * @param quote    The yield quote for the instrument in the market, a yield to worst.
     * @param scenario The market scenario to use.
     * @return The price of the bond at the time of the trade.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double priceFromYieldToWorst(YieldQuote quote, Scenario scenario);

    /**
     * Analyze the price from the yield to worst for a trade date, as {@link #priceFromYieldToWorst(YieldQuote,
     * Scenario)} prices it (MSRB Rule G-15's lower of call or maturity, F-006 design section 12). The analysis's
     * redemption ({@link YieldAnalysis#getPriceToDate()}, {@link YieldAnalysis#getRedemptionPrice()}) is the one that
     * sets the worst; where two give the same price, the later.
     *
     * @param quote    The yield quote for the instrument in the market, a yield to worst.
     * @param scenario The market scenario to use.
     * @return An analysis object that contains related measures in addition to the price and yield.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    YieldAnalysis priceAnalysisFromYieldToWorst(YieldQuote quote, Scenario scenario);

    /**
     * Calculate the yield to worst from the price for a trade date: the lowest of the yields to each date on which the
     * issuer may call the bond in whole and to maturity. This is MSRB Rule G-15's lower of call or maturity
     * (G-15(a)(i)(A)(5)) and FINRA's "the lower of yield to call (if the bond is callable) or yield to maturity, or
     * so-called "yield-to-worst"" (Regulatory Notice 08-52), as
     * {@link com.soliscode.quant.calc.CashflowYieldToWorstCalculations} computes it (F-006 design section 12).
     *
     * ## Embedded Options
     * The redemptions are those of {@link #priceFromYieldToWorst(YieldQuote, Scenario)}; the bond's
     * {@link OptionConvention} is not read. A bond without options gives its yield to maturity, as
     * {@link #yieldFromPrice(PriceQuote, Scenario)} gives it.
     *
     * ## The conventions
     * The yield is solved as {@link #yieldFromPrice(PriceQuote, Scenario)} solves it: in the bond's yield basis,
     * with its cash flows, price convention and market convention, and the market convention's solver
     * configuration, or the default where it sets none. A yield to worst that no yield within the bounds gives is
     * refused with the solver's {@code SolverException} ({@code NO_BRACKET}); a redemption whose own yield lies
     * outside them is not.
     *
     * @param quote    The quote for the instrument in the market.
     * @param scenario The market scenario to use.
     * @return The yield to worst of the bond at the time of the trade.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double yieldToWorstFromPrice(PriceQuote quote, Scenario scenario);

    /**
     * Calculate the yield to worst from the price for a trade date, as
     * {@link #yieldToWorstFromPrice(PriceQuote, Scenario)} does (MSRB Rule G-15's lower of call or maturity, F-006
     * design section 12), solved within the accuracy, evaluations and bounds of the caller's solver configuration in
     * place of the market's.
     *
     * @param quote        The quote for the instrument in the market.
     * @param scenario     The market scenario to use.
     * @param solverConfig The accuracy, evaluations and bounds of the yield solver.
     * @return The yield to worst of the bond at the time of the trade.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double yieldToWorstFromPrice(PriceQuote quote, Scenario scenario, SolverConfig solverConfig);

    /**
     * Calculate the yield to worst from the price for a trade date stated in a basis other than the bond's own, as
     * {@link #yieldFromPrice(PriceQuote, InterestRateBasis, Scenario)} states a yield to maturity, with the
     * redemptions of {@link #yieldToWorstFromPrice(PriceQuote, Scenario)} (MSRB Rule G-15's lower of call or
     * maturity, F-006 design section 12).
     *
     * @param quote    The quote for the instrument in the market.
     * @param basis    The basis the yield is stated in.
     * @param scenario The market scenario to use.
     * @return The yield to worst of the bond, in the basis, at the time of the trade.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws NullPointerException if {@code basis} is {@code null}.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double yieldToWorstFromPrice(PriceQuote quote, InterestRateBasis basis, Scenario scenario);

    /**
     * Calculate the yield to worst from the price for a trade date, as
     * {@link #yieldToWorstFromPrice(PriceQuote, Scenario)} does (MSRB Rule G-15's lower of call or maturity, F-006
     * design section 12), and its related measures. The analysis's redemption ({@link YieldAnalysis#getPriceToDate()},
     * {@link YieldAnalysis#getRedemptionPrice()}) is the one that sets the worst; where two give the same price, the
     * later.
     *
     * @param quote    The quote for the instrument in the market.
     * @param scenario The market scenario to use.
     * @return An analysis object that contains related measures in addition to the price and yield.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    YieldAnalysis yieldToWorstAnalysisFromPrice(PriceQuote quote, Scenario scenario);

    /**
     * Calculate the yield to worst and its related measures from the price for a trade date, as
     * {@link #yieldToWorstAnalysisFromPrice(PriceQuote, Scenario)} does (MSRB Rule G-15's lower of call or maturity,
     * F-006 design section 12), solved within the accuracy, evaluations and bounds of the caller's solver
     * configuration in place of the market's.
     *
     * @param quote        The quote for the instrument in the market.
     * @param scenario     The market scenario to use.
     * @param solverConfig The accuracy, evaluations and bounds of the yield solver.
     * @return An analysis object that contains related measures in addition to the price and yield.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    YieldAnalysis yieldToWorstAnalysisFromPrice(PriceQuote quote, Scenario scenario, SolverConfig solverConfig);

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Z-Spread
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the z-spread of the bond from a market quote and a market scenario.
     *
     * ## Discount Curve
     * The z-spread is to the curve the quote names: the {@link ZSpreadQuote#getDiscountCurveSymbol() discount curve}
     * of a {@link ZSpreadQuote} or an {@link OASQuote}, on which the z-spread is solved from the quote's price. A bond
     * with options whose exercise depends on rates ({@link #hasRateDependentOptions()}) prices an {@code OASQuote} on
     * its rate lattice, on the curve and volatility the quote names, as {@link #priceFromOAS(OASQuote, Scenario)}
     * does; any other bond prices it as a z-spread at its value. A quote that names no curve (a {@link PriceQuote}, a
     * {@link YieldQuote} or a {@link SpreadQuote}) gives the z-spread to the discount curve of the quote's market, as
     * {@link #zSpreadFromPrice(PriceQuote, Scenario)} does. The scenario must hold that curve.
     *
     * @param quote     The quote for the instrument in the market.
     * @param scenario  The market scenario to use.
     * @return the z-spread.
     * @throws IllegalArgumentException if the result is solved from a price and no cash flow remains after the
     *         quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double zSpreadFromQuote(Quote quote, Scenario scenario);

    /**
     * Calculates the z-spread of the bond from a market quote and a market scenario. The z-spread is to the curve
     * chosen as for {@link #zSpreadFromQuote(Quote, Scenario)}.
     *
     * @param quote     The quote for the instrument in the market.
     * @param scenario  The market scenario to use.
     * @return the z-spread analysis.
     * @throws IllegalArgumentException if the result is solved from a price and no cash flow remains after the
     *         quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    ZSpreadAnalysis zSpreadAnalysisFromQuote(Quote quote, Scenario scenario);

    /**
     * Calculate the z-spread from the price for the bond. Each cashflow will be discounted to the settlement
     * date using the spread applied to the rate curve.
     *
     * ## Scenario Requirements
     * The {@code scenario} argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain the {@link ZeroRateCurve} used to discount the cashflows: a price
     * quote names no curve, so it is the discount curve of the quote's market,
     * {@code quote.getMarket().getDiscountCurveSymbol()}, the curve a {@link ZSpreadQuote} on that market names by
     * default. For indexed or floating rate bonds, a {@link Scenario} must be provided that contains
     * the {@link FactorPath} or {@link RatePath} to use to calculate the coupons payments; the same scenario values
     * them here as in {@link #priceFromZSpread(ZSpreadQuote, Scenario)}.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * ## Notes
     * For most sets of cashflows, there is no closed-form solution to calculate the z-spread, so a numerical solver
     * will be used. This will make this calculation typically take 4-6 times longer than the calculation of price from
     * the z-spread.
     *
     * @param quote      The quote for the instrument in the market.
     * @param scenario   The market scenario to use.
     * @return the z-spread of the cashflows at the price.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     */
    double zSpreadFromPrice(PriceQuote quote, Scenario scenario);

    /**
     * Analyze the z-spread from the price for the bond and calculate the present value and other associated
     * values. For a list of the associated values, see {@link ZSpreadAnalysis}. Each
     * cashflow will be discounted to the settlement date using the z-spread applied to the rate curve. Any embedded
     * options will be considered based upon the provided option convention.
     *
     * ## Scenario Requirements
     * The {@code scenario} argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain the {@link ZeroRateCurve} used to discount the cashflows: a price
     * quote names no curve, so it is the discount curve of the quote's market,
     * {@code quote.getMarket().getDiscountCurveSymbol()}, the curve a {@link ZSpreadQuote} on that market names by
     * default. For indexed or floating rate bonds, a {@link Scenario} must be provided that contains
     * the {@link FactorPath} or {@link RatePath} to use to calculate the coupons payments; the same scenario values
     * them here as in {@link #priceFromZSpread(ZSpreadQuote, Scenario)}.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * ## Notes
     * For most sets of cashflows, there is no closed-form solution to calculate the yield, so a numerical solver will
     * be used. This will make this calculation typically take 4-6 times longer than the calculation of price from the
     * yield.
     *
     * @param quote      The quote for the instrument in the market.
     * @param scenario   The market scenario to use.
     * @return An analysis object containing the z-spread and associated values.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     */
    ZSpreadAnalysis zSpreadAnalysisFromPrice(PriceQuote quote, Scenario scenario);

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Option Adjusted Spread
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the OAS of the bond from a market quote and a market scenario.
     *
     * ## Curve and Volatility
     * For a bond with no options whose exercise depends on rates ({@link #hasRateDependentOptions()}), a
     * {@link ZSpreadQuote} or an {@link OASQuote} gives its own value, on no lattice.
     * Otherwise the lattice is on the curve and volatility the quote names, and its market's where it names none: an
     * {@code OASQuote}'s own curve and volatility, a {@code ZSpreadQuote}'s curve with the volatility of its market,
     * and for a {@link PriceQuote}, a {@link YieldQuote} or a {@link SpreadQuote}, the discount curve and volatility of
     * the quote's market, as {@link #oasFromPrice(PriceQuote, Scenario)} uses. A lattice the scenario holds is read
     * under the quote's market's {@link BondMarket#getDiscountLatticeSymbol() discount-lattice symbol} for that
     * market's discount curve, and under the key of any other curve.
     *
     * @param quote     The quote for the instrument in the market.
     * @param scenario  The market scenario to use.
     * @return the option adjusted spread (OAS).
     * @throws IllegalArgumentException if the result is solved from a price and no cash flow remains after the
     *         quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double oasFromQuote(Quote quote, Scenario scenario);

    /**
     * Analyzes the OAS of the bond from a market quote and a market scenario. The lattice is chosen as for
     * {@link #oasFromQuote(Quote, Scenario)}. For a bond with no options whose exercise depends on rates
     * ({@link #hasRateDependentOptions()}), the analysis of an {@link OASQuote} or a {@link ZSpreadQuote} is its
     * z-spread analysis at the quoted spread, on the curve the quote names, with no lattice (F-007 requirements R-23).
     * It carries the volatility the quote names (a {@code ZSpreadQuote}'s market's) when the scenario holds it, and
     * its maximum life is the years on the curve's day count from settlement to the analysis's redemption date.
     *
     * @param quote     The quote for the instrument in the market.
     * @param scenario  The market scenario to use.
     * @return the OAS analysis.
     * @throws IllegalArgumentException if the result is solved from a price and no cash flow remains after the
     *         quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    OASAnalysis oasAnalysisFromQuote(Quote quote, Scenario scenario);

    /**
     * Calculate the option-adjusted spread (OAS) from the price for the bond: the spread to the rate lattice at which
     * the bond is worth the price, with its embedded options considered based upon its option convention.
     *
     * ## Scenario Requirements
     * The `scenario` argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain either the {@link RateLattice} to discount the cashflows on,
     * starting on the quote's settlement date, or else the {@link ZeroRateCurve} and {@link FactorPath} of
     * volatilities from which the bond builds one, rooted at that date. A price quote names no curve or volatility, so
     * they are the discount curve and volatility of the quote's market ({@link BondMarket#getDiscountCurveSymbol()},
     * {@link BondMarket#getVolatilitySymbol()}), and the lattice is held under that market's
     * {@link BondMarket#getDiscountLatticeSymbol() discount-lattice symbol}. The OAS and its analysis from a price,
     * and the present value, price and analysis from an {@link OASQuote} that names the same curve and volatility, all
     * value on that one lattice. For indexed or floating rate bonds, it must contain the
     * {@link FactorPath} or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote       The quote for the instrument in the market.
     * @param scenario    The market scenario to use.
     * @return the OAS for the bond based upon the price.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double oasFromPrice(PriceQuote quote, Scenario scenario);

    /**
     * Analyze the OAS from the price for the bond and calculate the present value and other associated
     * values. For a list of the associated values, see {@link OASAnalysis}. Each cashflow will be discounted to the
     * settlement date using the OAS applied to the rate lattice. Any embedded options will be considered based upon
     * the provided option convention.
     *
     * ## Scenario Requirements
     * The `scenario` argument must contain any market factors that are necessary to calculate the present value
     * for the bond. For all bonds, it must contain either the {@link RateLattice} to discount the cashflows on,
     * starting on the quote's settlement date, or else the {@link ZeroRateCurve} and {@link FactorPath} of
     * volatilities from which the bond builds one, rooted at that date. A price quote names no curve or volatility, so
     * they are the discount curve and volatility of the quote's market ({@link BondMarket#getDiscountCurveSymbol()},
     * {@link BondMarket#getVolatilitySymbol()}), and the lattice is held under that market's
     * {@link BondMarket#getDiscountLatticeSymbol() discount-lattice symbol}. The OAS and its analysis from a price,
     * and the present value, price and analysis from an {@link OASQuote} that names the same curve and volatility, all
     * value on that one lattice. For indexed or floating rate bonds, it must contain the
     * {@link FactorPath} or {@link RatePath} to use to calculate the coupons payments.
     *
     * ## Embedded Options
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * @param quote       The quote for the instrument in the market.
     * @param scenario    The market scenario to use.
     * @return the OAS for the bond based upon the price.
     * @throws IllegalArgumentException if no cash flow remains after the quote's settlement date (#54).
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    OASAnalysis oasAnalysisFromPrice(PriceQuote quote, Scenario scenario);

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Accrued Interest
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the accrued interest for the bond. For discount bonds that do not pay coupons, this will always return
     * zero.
     *
     * @param settleDate The settlement date.
     * @param scenario   The market scenario to use.
     * @return The accrued interest paid by the purchaser to the seller on the settlement date.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double accruedInterest(LocalDate settleDate, Scenario scenario);

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Other
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Returns the notional amount of the bond on a given settlement date: the original notional less the principal
     * payments scheduled before the date, each judged by its scheduled date, not its payment date
     * ({@code CashflowCalculations.remainingNotional}). For bonds that amortize, this value will decrease over time
     * between the original settlement date and the maturity date. On the date of a principal payment it is the
     * notional before that payment, so on the maturity date it is the notional redeemed at maturity, and after the
     * maturity date it is zero. Before the first principal payment, the original settlement date included, it is the
     * original notional.
     *
     * @param settleDate The settlement date to get the notional for.
     * @param scenario  The market scenario to use.
     * @return The notional value of the bond on the settlement date.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double notional(LocalDate settleDate, Scenario scenario);

    /**
     * Calculates the time between the settlement date and the maturity date as a decimal number of years. The number of
     * years will be computed based upon the year fraction methodology of the day count convention from the yield basis.
     *
     * @param settleDate The settlement date to calculate the number of years from.
     * @return The number of years between the settlement date and the maturity date.
     */
    double maturityInYears(LocalDate settleDate);

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Accessors
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Returns the cashflows for the bond from issuance to final maturity. This will be the full set of cashflows not
     * including the impact of any embedded options that might lead to early redemption or the cashflows that would
     * result from the exercise of those options.
     *
     * @return The cashflow schedule for the bond.
     * @see CashflowSchedule
     */
    CashflowSchedule getCashflows();

    /**
     * Returns the first date that the bond can settle after issuance.
     *
     * @return The first date the bond can settle after issuance.
     */
    LocalDate getFirstSettleDate();

    /**
     * Returns the price of the bond at issuance.
     *
     * @return The price of the bond at issuance.
     */
    double getOfferingPrice();

    /**
     * Returns the yield of the bond at issuance as a decimal value (i.e. 5% = 0.05)
     *
     * @return The yield of the bond at issuance.
     */
    double getOfferingYield();

    /**
     * Returns the original notional amount of the bond at issuance. The original notional can be set to any value when
     * the bond is constructed, but by convention it will normally be set to 100.
     *
     * @return The original notional amount of the bond.
     */
    double getOriginalNotional();

    /**
     * Returns the basis (convention) used to compute the yield.
     *
     * @return The basis used to compute the yield.
     * @see InterestRateBasis
     */
    InterestRateBasis getYieldBasis();

    /**
     * Returns the price quoting convention for the bond that determines if the market price is quoted as clean price
     * (i.e. no accrued interest) or dirty price (i.e. with accrued interest).
     *
     * @return The price quoting convention
     * @see PriceConvention
     */
    PriceConvention getPriceConvention();

    /**
     * The date of the maturity of the bond. For bonds with multiple principal payments, this will be the date of the
     * final principal payment.
     *
     * @return The date of the maturity of the bond.
     */
    LocalDate getMaturityDate();

    /**
     * Indicates if the bond has embedded options that if exercised result in either partial or full payments of the
     * principal prior to the maturity date or result in a fundamental change in the cashflow schedule: whether
     * {@link #getOptions()} holds any. The analytics that choose between OAS and z-spread do not read it: they read
     * {@link #hasRateDependentOptions()}.
     *
     * @return {@code true} if the bond has embedded options and {@code false} if it does not.
     */
    boolean hasOptions();

    /**
     * Indicates if the bond has an embedded option whose exercise depends on rates (F-007 requirements R-21): an
     * option the walks consider under the bond's option convention ({@link EmbeddedOption#isConsideredBy}), not
     * defeased, whose exercise under the strategy the convention gives it depends on the bond's value
     * ({@link EmbeddedOption#isExerciseRateDependent}). Such a bond is valued on the OAS rate lattice by the
     * analytics that choose between OAS and z-spread ({@link #presentValue(LocalDate, Scenario)}, and the quote
     * analytics given an {@link OASQuote}, or a {@link ZSpreadQuote} for its OAS and OAS analysis). Any other bond is
     * valued by them on the discount curve, as a z-spread, with its options applied by the convention, and needs no
     * volatility. The option counted takes no trade date, so an option that has expired by a trade date is counted.
     *
     * @return {@code true} if the bond has an embedded option whose exercise depends on rates.
     */
    default boolean hasRateDependentOptions() {
        final OptionConvention convention = getOptionConvention();
        final List<EmbeddedOption> options = getOptions();
        return options.stream().anyMatch(option -> !option.isDefeased() && option.isConsideredBy(convention, options)
                && option.isExerciseRateDependent(convention.getStrategyForOption(option)));
    }

    /**
     * Returns a list of the embedded options that are part of the bond.
     *
     * @return A list of the embedded options.
     * @see EmbeddedOption
     */
    List<EmbeddedOption> getOptions();

    /**
     * Returns the convention that will determine how options are handled when performing price, yield, or spread
     * calculations for the bond. This determined what "kind" of yield is being used (e.g. Price To Maturity, Price to
     * Worst, Price to Put, etc.). This is the strategy that will be used by default based upon the conventions in the
     * market. Calculation methods will provide a parameter to modify the option convention used so that other yields
     * can be calculated.
     *
     * @return the option convention to used to determine how to handle embedded options during calculation.
     * @see OptionConventions
     */
    OptionConvention getOptionConvention();

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Builder
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Common builder interface for all bond builder classes.
     *
     * @param <B>  The builder class.
     * @param <I>  The bond class.
    */
    interface Builder<B extends Bond.Builder<B, I>, I extends Bond>
            extends Instrument.Builder<B, BondMarket, I>, OptionHostBuilder {

        /**
         * Set the first date the bond can settle after issuance into the builder.
         *
         * @param firstSettlementDate The first date the bond can settle after issuance.
         * @return The builder instance.
         * @throws NullPointerException if {@code firstSettlementDate} argument is null.
         */
        B setFirstSettleDate(LocalDate firstSettlementDate);

        /**
         * Returns the first date after issuance the bond can settle if it has been set. If it has not been set it will
         * return {@code Optional.empty()}.
         *
         * @return an {@code Optional} containing the first settlement date if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         */
        Optional<LocalDate> getFirstSettleDate();

        /**
         * Sets the maturity date for the bond into the builder.
         * @param maturityDate The maturity date for the bond.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code maturityDate} argument is null.
         */
        B setMaturityDate(LocalDate maturityDate);

        /**
         * Returns the maturity date for the bond if it has been set into the builder. If it has not been set it will
         * return {@code Optional.empty()}.
         *
         * @return an {@code Optional} containing the maturity date if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         */
        @Override
        Optional<LocalDate> getMaturityDate();

        /**
         * Sets the interest rate basis used for computing the yield. Setting the basis will set the individual builder
         * fields:
         * <ul>
         *  <li> Day Count Convention </li>
         *  <li> Compounding Convention </li>
         *  <li> Compounding Frequency </li>
         * </ul>
         * <p>Each of these values can be subsequently overridden using the individual setter methods. For example, the
         * code below sets the yield basis for the U.S. Treasury market, but overrides the compounding method to be
         * simple compounding instead of the default for the Treasury market (i.e. periodic compounding)</p>
         * ```java
         *     Bond bond = new FixedCouponBond.Builder()
         *              .setYieldBasis(InterestRateBases.US_TREASURY_BOND)
         *              .setCompounding(CompoundingMethod.SIMPLE)
         *              .build();
         * ```
         * @param yieldBasis The yield basis to set into the builder.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code yieldBasis} argument is null.
         * @see InterestRateBases
         */
        B setYieldBasis(InterestRateBasis yieldBasis);

        /**
         * Sets the day count convention used to calculate the yield. The possible day count conventions
         * can be found it {@link DayCounts}.
         * @param dayCount The day count convention to use.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code dayCount} argument is null.
         * @see DayCounts
         */
        B setYieldDayCount(DayCount dayCount);

        /**
         * Returns the yield day count if it has been set. If it has not been set it will
         * return {@code Optional.empty()}.
         *
         * @return an {@code Optional} containing the day count used to compute the yield  if it has been set into the
         *         builder and {@code Optional.empty()} if it has not.
         * @see DayCount
         */
        Optional<DayCount> getYieldDayCount();


        /**
         * Sets the compounding frequency used to calculate the yield.
         * @param frequency compounding frequency to use.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code frequency} argument is null.
         * @see Frequency
         */
        B setYieldFrequency(Frequency frequency);

        /**
         * Gets the compounding frequency used to calculate the yield. If it has not been set it will
         * return {@code Optional.empty()}.
         * @return the compounding frequency.
         * @see Frequency
         */
        Optional<Frequency> getYieldFrequency();

        /**
         * Sets the compounding method used to calculate the yield. The possible values for compounding method can
         * be found in the {@link CompoundingMethod} class.
         * @param compounding compounding method to use.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code compounding} argument is null.
         * @see CompoundingMethod
         */
        B setYieldCompounding(Compounding compounding);

        /**
         * Gets the compounding method used to calculate the yield if it has been set. If it has not been set it will
         * return {@code Optional.empty()}.
         * @return the compounding method.
         * @see CompoundingMethod
         */
        Optional<Compounding> getYieldCompounding();

        /**
         * Sets the original notional amount for the bond at the time of issuance.
         * @param notional The original notional amount.
         * @return An instance of the builder.
         */
        B setOriginalNotional(double notional);

        /**
         * Gets the original notional amount for the bond at the time of issuance if it has been set into the
         * builder. If it has not been set it will return {@code Optional.empty()}.
         *
         * @return the originalNotionalOption
         */
        @Override
        Optional<Double> getOriginalNotional();

        /**
         * Gets the default number of days of notice for a call of an option built into this bond: those of the
         * market set into the builder, or of {@link Markets#DEFAULT_BOND_MARKET} when none has been set.
         *
         * @return the default call notice days.
         */
        @Override
        default int getDefaultCallNoticeDays() {
            return getMarket().orElse(Markets.DEFAULT_BOND_MARKET).getDefaultCallNoticeDays();
        }

        /**
         * Sets the yield at the time of the original offering.
         * @param offeringYield The yield at the original offering.
         * @return An instance of the builder.
         */
        B setOfferingYield(double offeringYield);

        /**
         * Gets the yield at the time of the original offering if it has been set into the builder. If it has not
         * been set it will return {@code Optional.empty()}.
         * @return The yield at the original offering.
         */
        Optional<Double> getOfferingYield();

        /**
         * Sets the price at the time of the original offering.
         * @param offeringPrice The price at the original offering.
         * @return An instance of the builder.
         */
        B setOfferingPrice(double offeringPrice);

        /**
         * Gets the price at the time of the original offering if it has been set into the builder. If it has not
         * been set it will return {@code Optional.empty()}.
         * @return The price at the original offering.
         */
        Optional<Double> getOfferingPrice();

        /**
         * Sets the price convention to be used for the bond. The possible values of price convention can be found
         * in the {@link PriceConvention}.
         * @param priceConvention the price convention to set
         * @return An instance of the builder.
         * @throws NullPointerException if {@code priceConvention} argument is null.
         * @see PriceConvention
         */
        B setPriceConvention(PriceConvention priceConvention);

        /**
         * Gets the price convention to be used for the bond if it has been set into the builder. If it has not
         * been set it will return {@code Optional.empty()}.
         * @return the price convention.
         */
        Optional<PriceConvention> getPriceConvention();
    }
}
