package com.soliscode.quant.instrument;

import java.time.LocalDate;

import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.calc.ZSpreadAnalysis;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.Symbol;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.QuoteTypeNotSupported;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;

/**
 * This is the interface for bonds that pay a floating rate of interest. The index rate that the coupon rate will
 * is provided to the methods as a {@link RatePath} object.
*
 * <p>For many of the methods defined in this interface, An {@link OptionConvention}
 * is provided to select how options will be considered during the price calculations. Different option strategies
 * will result in different types of price-yield calculations:</p>
* <table>
*   <caption>Using options strategies for different yield types.</caption>
*   <thead>
*     <tr><th>Strategy</th><th>Calculation</th></tr>
*   </thead>
*   <tbody>
*     <tr><td>{@link OptionConventions#ALL_NEVER OptionConventions.NONE}</td>
*         <td>Yield to Maturity</td></tr>
*     <tr><td>{@link OptionConventions#FIRST_CALL OptionConventions.FIRST_CALL}
*         </td><td>Yield to Worst</td></tr>
*     <tr><td>{@link OptionConventions#FIRST_PUT OptionConventions.FIRST_PUT}</td>
*         <td>Yield to Put</td></tr>
*     </tbody>
* </table>
 */
public interface FloatingRateBond extends Bond {

    /**
     * Gets the factor key used to get the index rates from scenario the are used to calculate the interest payments.
     * @return the index rate factor key.
     */
    Symbol<RatePath> getIndexRateSymbol();

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the present value of the bond from a market quote.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond the
     * index rate. If it is called on a bond that does need other market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param quote         The quote for the instrument in the market.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return The present value of the instrument.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     * @throws QuoteTypeNotSupported if the quote is not a supported type (i.e. {@link PriceQuote},
     *                               {@link YieldQuote}, {@link SpreadQuote}).
     */
    default double presentValueFromQuote(final Quote quote, final RatePath indexRatePath) {
        return presentValueFromQuote(quote, Scenario.of(getIndexRateSymbol(), indexRatePath));
    }

    /**
     * Computes the present value from the price. The present value will be the price minus any accrued interest.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond
     * the index rate for calculation. If it is called on a bond that does need market factors (e.g. convertible
     * bonds), it will throw a {@link MissingFactorException}.
     *
     * @param price       The price of the bond for the settlement date.
     * @param tradeDate   The trade date to compute the price for.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return The present value of the bond.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double presentValueFromPrice(final LocalDate tradeDate, final double price, final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate).build();
        return presentValueFromPrice(quote, Scenario.of(getIndexRateSymbol(), indexRatePath));
    }

    /**
     * Calculate the present value from the yield for a settlement date. The yield is the rate of return used to
     * calculate the present value of all the cashflows.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond
     * the index rate for calculation. If it is called on a bond that does need market factors (e.g. convertible
     * bonds), it will throw a {@link MissingFactorException}.
     *
     * @param tradeDate    The trade date to compute the price for.
     * @param yield        The yield of the bond for the settlement date.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return The price of the bond.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double presentValueFromYield(final LocalDate tradeDate, final double yield, final RatePath indexRatePath) {
        final YieldQuote quote = YieldQuote.builder(this).setYield(yield).setTradeDate(tradeDate).build();
        return presentValueFromYield(quote, Scenario.of(getIndexRateSymbol(), indexRatePath));
    }

    /**
     * Calculate the present value from the spread to the zero-rate curve (z-spread) for the bond. Each cashflow will
     * be discounted to the settlement date using the z-spread applied to the zero rate curve. Any embedded options
     * will be considered based upon the option convention convention for the bond.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond the
     * index rate for calculation. If it is called on a bond that does need market factors (e.g. convertible bonds),
     * it will throw a {@link MissingFactorException}.
     *
     * @param tradeDate     The trade date.
     * @param zSpread       The spread to the zero rate curve to use.
     * @param zeroCurve     The zero-rate curve used to discount the cashflows.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the present value.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double presentValueFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final RatePath indexRatePath) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this)
            .setSpread(zSpread)
            .setTradeDate(tradeDate)
            .build();
        Scenario scenario = Scenario.builder()
            .addFactor(getIndexRateSymbol(), indexRatePath)
            .addFactor(getMarket().getDiscountCurveSymbol(), zeroCurve)
            .build();
        return presentValueFromZSpread(quote, scenario);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the price of the bond from a market quote and a market scenario.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond
     * the index rate for calculation. If it is called on a bond that does need market factors (e.g. convertible
     * bonds), it will throw a {@link MissingFactorException}.
     *
     * @param quote         The quote for the instrument in the market.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return The present value of the instrument.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     * @throws QuoteTypeNotSupported if the quote is not a supported type (i.e. {@link PriceQuote},
     *                               {@link YieldQuote}, {@link SpreadQuote}).
     */
    default double priceFromQuote(final Quote quote, final RatePath indexRatePath) {
        return priceFromQuote(quote, Scenario.of(getIndexRateSymbol(), indexRatePath));
    }

    /**
     * Calculate the price from the yield for a trade date. The yield is the rate of return used
     * to calculate the present value of all the cashflows. The price will be calculated from the
     * present value based upon the accrued interest (for coupon paying bonds) and the
     * {@link PriceConvention} that will determine if the accrued interest
     * is included in the price (i.e. dirty price) or not (i.e. clean price).
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond
     * the index rate for calculation. If it is called on a bond that does need market factors (e.g. convertible
     * bonds), it will throw a {@link MissingFactorException}.
     *
     * @param tradeDate     The date that the bond is traded.
     * @param yield         The yield of the bond at the time of the trade.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return The price of the bond at the time of the trade.
     */
    default double priceFromYield(final LocalDate tradeDate, final double yield, final RatePath indexRatePath) {
        final YieldQuote quote = YieldQuote.builder(this).setYield(yield).setTradeDate(tradeDate).build();
        return priceFromYield(quote, Scenario.of(getIndexRateSymbol(), indexRatePath));
    }

    /**
     * Analyze the price and the yield for a trade date. The yield is the rate of return used
     * to calculate the present value of all the cashflows. The price will be calculated from the
     * present value based upon the accrued interest (for coupon paying bonds) and the
     * {@link PriceConvention}
     * that will determine if the accrued interest is included in the price (i.e. dirty price) or not
     * (i.e. clean price). The analysis object that is returned will contain other related measures for the
     * bond at that price. See {@link YieldAnalysis}.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond
     * the index rate for calculation. If it is called on a bond that does need market factors (e.g. convertible
     * bonds), it will throw a {@link MissingFactorException}.
     *
     * @param tradeDate     The date that the bond is traded.
     * @param yield         The yield of the bond at the time of the trade.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return  An analysis object that contains related measures in addition to the price and yield.
     */
    default YieldAnalysis priceAnalysisFromYield(final LocalDate tradeDate, final double yield,
            final RatePath indexRatePath) {
        final YieldQuote quote = YieldQuote.builder(this).setYield(yield).setTradeDate(tradeDate).build();
        return priceAnalysisFromYield(quote, Scenario.of(getIndexRateSymbol(), indexRatePath));
    }

    /**
     * Calculate the price from the z-spread for the bond. Each cashflow will be discounted to the settlement
     * date using the z-spread applied to the rate curve.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond
     * the index rate for calculation. If it is called on a bond that does need market factors (e.g. convertible
     * bonds), it will throw a {@link MissingFactorException}.
     *
     * @param zSpread       The z-spread used to calculate the discount rate.
     * @param tradeDate     The settlement date to discount the cashflows to.
     * @param zeroCurve     The zero-rate curve used to discount the cashflows.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the price for the bond based upon the z-spread.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double priceFromZSpread(final LocalDate tradeDate, final double zSpread, final ZeroRateCurve zeroCurve,
            final RatePath indexRatePath) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this)
            .setSpread(zSpread)
            .setTradeDate(tradeDate)
            .build();
        Scenario scenario = Scenario.builder()
            .addFactor(getIndexRateSymbol(), indexRatePath)
            .addFactor(getMarket().getDiscountCurveSymbol(), zeroCurve)
            .build();
        return priceFromZSpread(quote, scenario);
    }

    /**
     * Analyze the price and the z-spread for the bond. Each cashflow will be discounted to the settlement
     * date using the z-spread applied to the rate curve.
     * <p>
     * The analysis object that is returned will contain other related measures for the bond at that z-spread. For a
     * complete description of the measures see {@link ZSpreadAnalysis}.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond
     * the index rate for calculation. If it is called on a bond that does need market factors (e.g. convertible
     * bonds), it will throw a {@link MissingFactorException}.
     *
     * @param zSpread       The z-spread used to calculate the discount rate.
     * @param tradeDate     The settlement date to discount the cashflows to.
     * @param zeroCurve     The zero-rate curve used to discount the cashflows.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the price for the bond based upon the z-spread.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default ZSpreadAnalysis priceAnalysisFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final RatePath indexRatePath) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this)
            .setSpread(zSpread)
            .setTradeDate(tradeDate)
            .build();
        Scenario scenario = Scenario.builder()
            .addFactor(getIndexRateSymbol(), indexRatePath)
            .addFactor(getMarket().getDiscountCurveSymbol(), zeroCurve)
            .build();
        return priceAnalysisFromZSpread(quote, scenario);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the price of the bond from a market quote and a market scenario.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond
     * the index rate for calculation. If it is called on a bond that does need market factors (e.g. convertible
     * bonds), it will throw a {@link MissingFactorException}.
     *
     * @param quote         The quote for the instrument in the market.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the yield.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     * @throws QuoteTypeNotSupported if the quote is not a supported type (i.e. {@link PriceQuote},
     *                               {@link YieldQuote}, {@link SpreadQuote}).
     */
    default double yieldFromQuote(final Quote quote, final RatePath indexRatePath) {
        return yieldFromQuote(quote, Scenario.of(getIndexRateSymbol(), indexRatePath));
    }

    /**
     * Calculate the yield from the price for a trade date. The yield is the rate of return used to calculate the
     * present value of all the cashflows. The yield will be calculated from the present value based upon the price
     * and accrued interest (for coupon paying bonds) and the {@link PriceConvention} that
     * will determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price).
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond the
     * index rate path for calculation. If it is called on a bond that does need other market factors (e.g.
     * convertible bonds), it will throw a {@link MissingFactorException}.
     *
     * @param tradeDate     The date that the bond is traded.
     * @param price         The price of the bond at the time of the trade.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return The yield of the bond at the time of the trade.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double yieldFromPrice(final LocalDate tradeDate, final double price, final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate).build();
        return yieldFromPrice(quote, Scenario.of(getIndexRateSymbol(), indexRatePath));
    }

    /**
     * Calculate the yield from the price for a trade date. The yield is the rate of return used to calculate the
     * present value of all the cashflows. The yield will be calculated from the present value based upon the price
     * and accrued interest (for coupon paying bonds) and the {@link PriceConvention} that
     * will determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price).
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond the
     * index rate path for calculation. If it is called on a bond that does need other market factors (e.g.
     * convertible bonds), it will throw a {@link MissingFactorException}.
     *
     * @param tradeDate     The date that the bond is traded.
     * @param price         The price of the bond at the time of the trade.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return The yield of the bond at the time of the trade.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default YieldAnalysis yieldAnalysisFromPrice(final LocalDate tradeDate, final double price,
        final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this).setPrice(price).setTradeDate(tradeDate).build();
        return yieldAnalysisFromPrice(quote, Scenario.of(getIndexRateSymbol(), indexRatePath));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Z-Spread
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the z-spread from the price for the bond. Each cashflow will be discounted to the settlement
     * date using the spread applied to the rate curve.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for floating rate bonds that do not need any market factors beyond the
     * index rate path for calculation. If it is called on a bond that does need other market factors (e.g.
     * convertible bonds), it will throw a {@link MissingFactorException}.
     * <p>
     * For most sets of cashflows, there is no closed-form solution to calculate the z-spread, so a numerical solver
     * will be used. This will make this calculation typically take 4-6 times longer than the calculation of price from
     * the z-spread.
     *
     * @param tradeDate     The date that the bond would trade on.
     * @param price         The price to use to calculate the yield.
     * @param zeroCurve     The zero-rate curve used to discount the cashflows.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return the price for the cashflows based upon the z-spread.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double zSpreadFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve,
            final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this)
            .setPrice(price)
            .setTradeDate(tradeDate)
            .build();
        Scenario scenario = Scenario.builder()
            .addFactor(getIndexRateSymbol(), indexRatePath)
            .addFactor(getMarket().getDiscountCurveSymbol(), zeroCurve)
            .build();
        return zSpreadFromPrice(quote, scenario);
    }

    /**
     * Analyze the z-spread from the price for the bond and calculate the present value and other associated
     * values. For a list of the associated values, see {@link ZSpreadAnalysis}. Each
     * cashflow will be discounted to the settlement date using the z-spread applied to the rate curve. Any embedded
     * options will be considered based upon the provided option convention.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     * <p>
     * For most sets of cashflows, there is no closed-form solution to calculate the yield, so a numerical solver will
     * be used. This will make this calculation typically take 4-6 times longer than the calculation of price from the
     * yield.
     *
     * @param tradeDate     The date that the bond would trade on.
     * @param price         The price to use to calculate the yield.
     * @param zeroCurve     The zero-rate curve used to discount the cashflows.
     * @param indexRatePath The rates used to calculate coupon payments.
     * @return An analysis object containing the z-spread and associated values.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default ZSpreadAnalysis zSpreadAnalysisFromPrice(final LocalDate tradeDate, final double price,
            final ZeroRateCurve zeroCurve, final RatePath indexRatePath) {
        final PriceQuote quote = PriceQuote.builder(this)
            .setPrice(price)
            .setTradeDate(tradeDate)
            .build();
        Scenario scenario = Scenario.builder()
            .addFactor(getIndexRateSymbol(), indexRatePath)
            .addFactor(getMarket().getDiscountCurveSymbol(), zeroCurve)
            .build();
        return zSpreadAnalysisFromPrice(quote, scenario);
    }
}
